package com.taskmailassist.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.mapper.MailIntegrationMapper;

@Service
public class MailIntegrationService {
    private static final int MAX_ATTACHMENT_BYTES=3*1024*1024-1;
    private final MailIntegrationMapper db; private final DocumentMapper documents; private final Phase5Service drafts; private final JsonMapper json; private final WorkspaceService workspaces; private final Map<String,MailProvider> providers; private final WorkspaceAccessService access;
    public MailIntegrationService(MailIntegrationMapper db,DocumentMapper documents,Phase5Service drafts,JsonMapper json,WorkspaceService workspaces,List<MailProvider> providers,WorkspaceAccessService access){this.db=db;this.documents=documents;this.drafts=drafts;this.json=json;this.workspaces=workspaces;this.access=access;this.providers=new HashMap<>();providers.forEach(p->this.providers.put(p.provider(),p));}
    public List<Map<String,Object>> accounts(String ws){requireWs(ws);return db.accounts(ws);}
    public List<Map<String,Object>> histories(String ws){requireWs(ws);return db.histories(ws);}
    public List<Map<String,Object>> mappings(String ws){requireWs(ws);return db.mappings(ws);}
    public String outlookAuthorizationUrl(String ws,String state,String codeVerifier){
        access.requireWrite(ws);
        requireWs(ws);
        MailProvider provider=providers.get("OUTLOOK");
        if(provider==null) throw bad("Outlook integration is unavailable");
        String challenge=pkceChallenge(codeVerifier);
        try{return provider.authorizationUrl(state,challenge);}
        catch(RuntimeException ex){throw bad(ex.getMessage());}
    }
    @Transactional public Map<String,Object> outlookCallback(String ws,String code,String codeVerifier){
        access.requireWrite(ws);
        requireWs(ws);
        MailProvider provider=providers.get("OUTLOOK");
        if(provider==null) throw bad("Outlook integration is unavailable");
        Map<String,Object> oauth=provider.exchangeAuthorizationCode(code,codeVerifier);
        Map<String,Object> existing=db.accountByKey(ws,"OUTLOOK",String.valueOf(oauth.get("accountKey")));
        Map<String,Object> row=new HashMap<>();
        row.put("id",existing==null?UUID.randomUUID().toString():existing.get("id"));
        row.put("ws",ws);row.put("provider","OUTLOOK");
        row.put("accountKey",oauth.get("accountKey"));row.put("email",oauth.get("email"));row.put("mode","OAUTH");
        row.put("access",oauth.get("access"));row.put("refresh",oauth.get("refresh"));row.put("expires",oauth.get("expires"));
        row.put("scopes",oauth.get("scopes"));row.put("status","CONNECTED");
        if(existing==null)db.addAccount(row);else{
            Map<String,Object> update=new HashMap<>();
            update.put("ws",ws);update.put("id",row.get("id"));update.put("access",row.get("access"));update.put("refresh",row.get("refresh"));
            update.put("expires",row.get("expires"));update.put("scopes",row.get("scopes"));update.put("email",row.get("email"));update.put("status","CONNECTED");
            db.updateOAuthAccount(update);
        }
        return db.account(ws,String.valueOf(row.get("id")));
    }
    @Transactional public Map<String,Object> demoAccount(String ws,String provider){access.requireWrite(ws);requireWs(ws);String p=provider.toUpperCase(Locale.ROOT);if(!Set.of("OUTLOOK","GMAIL").contains(p))throw bad("Unsupported provider");String id=UUID.randomUUID().toString();Map<String,Object>row=new HashMap<>();row.put("id",id);row.put("ws",ws);row.put("provider",p);row.put("accountKey","demo-"+p.toLowerCase(Locale.ROOT));row.put("email",p.equals("OUTLOOK")?"demo.outlook@example.test":"demo.gmail@example.test");row.put("mode","DEMO");row.put("access",null);row.put("refresh",null);row.put("expires",null);row.put("scopes","[]");row.put("status","CONNECTED");db.addAccount(row);return db.account(ws,id);}
    public List<Map<String,Object>> mailbox(String ws,String provider){
        requireWs(ws); String filter=provider==null?"":provider.toUpperCase(Locale.ROOT);
        List<Map<String,Object>> result=new ArrayList<>();
        for(Map<String,Object> row:db.mailbox(ws)) {
            if(!filter.isBlank()&&!filter.equals(String.valueOf(row.get("provider"))))continue;
            Map<String,Object> item=new LinkedHashMap<>(row);
            try { item.putAll(json.readValue(String.valueOf(row.get("payloadJson")),new tools.jackson.core.type.TypeReference<Map<String,Object>>(){})); }
            catch(RuntimeException ignored) { }
            item.remove("payloadJson");item.put("status","DRAFT");
            result.add(item);
        }
        return result;
    }
    @Transactional public void disconnect(String ws,String accountId){access.requireWrite(ws);requireWs(ws);if(db.deleteAccount(ws,accountId)==0)throw notFound();}
    public Map<String,Object> status(String ws,String accountId){requireWs(ws);Map<String,Object>a=db.account(ws,accountId);if(a==null)throw notFound();return a;}
    @Transactional public Map<String,Object> saveDraft(String ws,String serviceProvider,String accountId,String draftId){
        access.requireWrite(ws);
        requireWs(ws);
        String p=serviceProvider.toUpperCase(Locale.ROOT);
        Map<String,Object> account=db.account(ws,accountId);
        if(account==null||!p.equals(String.valueOf(account.get("provider"))))throw notFound();
        Map<String,Object> draft=drafts.drafts(ws).stream().filter(x->draftId.equals(String.valueOf(x.get("id")))).findFirst().orElseThrow(MailIntegrationService::notFound);
        List<Map<String,Object>> files=documents.attachmentFiles(ws,draftId);
        long total=0;
        List<MailProvider.Attachment> attachments=new ArrayList<>();
        for(Map<String,Object> f:files){
            byte[] bytes=(byte[])f.get("content");
            if(bytes==null||bytes.length>MAX_ATTACHMENT_BYTES)throw bad("Attachments must be smaller than 3 MB");
            total+=bytes.length;
            if(total>MAX_ATTACHMENT_BYTES)throw bad("Total attachment size must be smaller than 3 MB");
            attachments.add(new MailProvider.Attachment(String.valueOf(f.get("id")),String.valueOf(f.get("filename")),mime(String.valueOf(f.get("format"))),bytes));
        }
        String version=version(draft,files);
        Map<String,Object> lookup=new HashMap<>();
        lookup.put("ws",ws);lookup.put("draft",draftId);lookup.put("provider",p);lookup.put("accountId",accountId);lookup.put("version",version);
        Map<String,Object> existing=db.mapping(lookup);
        if(existing!=null&&"SUCCESS".equals(String.valueOf(existing.get("status")))){
            Map<String,Object> already=new LinkedHashMap<>();
            already.put("status","ALREADY_SAVED");
            already.put("mappingId",existing.get("id"));
            already.put("externalDraftId",Objects.toString(existing.get("externalDraftId"),""));
            already.put("attachmentCount",files.size());
            return already;
        }
        String mappingId=existing==null?UUID.randomUUID().toString():String.valueOf(existing.get("id"));
        Map<String,Object> history=baseHistory(ws,draftId,p,accountId);
        try{
            MailProvider provider=providers.get(p);
            if(provider==null)throw new IllegalStateException("Provider unavailable");
            account=provider.prepareAccount(account);
            if(account.containsKey("accessToken")){
                Map<String,Object> refreshed=new HashMap<>();
                refreshed.put("ws",ws);refreshed.put("id",accountId);
                refreshed.put("access",account.get("encryptedAccessToken"));refreshed.put("refresh",account.get("encryptedRefreshToken"));
                refreshed.put("expires",account.get("tokenExpiresAt"));refreshed.put("scopes",String.valueOf(account.getOrDefault("scopesJson","[]")));
                refreshed.put("email",account.get("displayEmail"));refreshed.put("status","CONNECTED");
                db.updateOAuthAccount(refreshed);
            }
            MailProvider.DraftResult result=provider.createDraft(account,draft,attachments);
            Map<String,Object> m=new HashMap<>();
            m.put("id",mappingId);m.put("ws",ws);m.put("draftId",draftId);m.put("provider",p);m.put("accountId",accountId);
            m.put("externalId",result.externalId());m.put("version",version);m.put("status","SUCCESS");m.put("error",null);
            if(existing==null)db.addMapping(m);else db.updateMapping(m);
            int i=0;
            for(Map<String,Object> f:files){
                Map<String,Object> a=new HashMap<>();
                a.put("id",UUID.randomUUID().toString());a.put("mappingId",mappingId);a.put("documentId",f.get("id"));
                a.put("filename",f.get("filename"));a.put("size",f.get("sizeBytes"));a.put("status","SUCCESS");
                a.put("externalAttachmentId",i<result.attachmentIds().size()?result.attachmentIds().get(i++):"");
                a.put("error",null);db.addAttachment(a);
            }
            history.put("status","SUCCESS");history.put("externalId",result.externalId());history.put("attachmentCount",files.size());db.addHistory(history);
            return Map.of("status","SUCCESS","mappingId",mappingId,"externalDraftId",result.externalId(),"attachmentCount",files.size());
        }catch(RuntimeException ex){
            String externalId=null;
            if(ex instanceof OutlookDraftService.GraphDraftException graph)externalId=graph.externalDraftId();
            Map<String,Object> m=new HashMap<>();
            m.put("id",mappingId);m.put("ws",ws);m.put("draftId",draftId);m.put("provider",p);m.put("accountId",accountId);
            m.put("externalId",externalId!=null?externalId:(existing==null?null:existing.get("externalDraftId")));
            m.put("version",version);m.put("status","FAILED");m.put("error",limit(ex.getMessage(),1000));
            if(existing==null)db.addMapping(m);else db.updateMapping(m);
            history.put("status","FAILED");history.put("externalId",externalId);history.put("error",limit(ex.getMessage(),1000));db.addHistory(history);
            throw bad(ex.getMessage());
        }
    }
    private Map<String,Object> baseHistory(String ws,String draft,String p,String account){Map<String,Object>x=new HashMap<>();x.put("id",UUID.randomUUID().toString());x.put("ws",ws);x.put("draftId",draft);x.put("provider",p);x.put("accountId",account);x.put("operation","CREATE_DRAFT");x.put("status","RUNNING");x.put("externalId",null);x.put("attachmentCount",0);x.put("error",null);return x;}
    private String version(Map<String,Object>d,List<Map<String,Object>>f){StringBuilder s=new StringBuilder();for(String k:List.of("id","to","cc","bcc","subject","body","kind"))s.append(k).append('=').append(Objects.toString(d.get(k),"")).append('\n');for(Map<String,Object>x:f)s.append(x.get("id")).append(':').append(x.get("sizeBytes"));return sha(s.toString());}
    private String sha(String x){try{byte[]b=MessageDigest.getInstance("SHA-256").digest(x.getBytes(StandardCharsets.UTF_8));return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}catch(Exception e){throw new IllegalStateException(e);}}
    private String pkceChallenge(String verifier){try{byte[] b=MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.UTF_8));return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}catch(Exception e){throw new IllegalStateException(e);}}
    private String mime(String f){return switch(f.toLowerCase(Locale.ROOT)){case "xlsx"->"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";case "docx"->"application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "pdf"->"application/pdf";case "png"->"image/png";case "jpg","jpeg"->"image/jpeg";case "csv"->"text/csv";default->"text/plain";};}
    private void requireWs(String ws){access.requireRead(ws);if(ws==null||workspaces.list().stream().noneMatch(w->w.id().equals(ws)))throw notFound();}
    private String limit(String s,int n){return s==null?"":s.substring(0,Math.min(n,s.length()));}private static ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s==null?"Integration failed":s);}private static ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND);}
}
