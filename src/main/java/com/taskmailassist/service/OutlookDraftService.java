package com.taskmailassist.service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OutlookDraftService implements MailProvider {
    private final JsonMapper json;
    private final HttpClient http;
    private final String clientId;
    private final String clientSecret;
    private final String tenantId;
    private final String redirectUri;
    private final String encryptionKey;

    public OutlookDraftService(JsonMapper json,
            @Value("${microsoft.client-id:}") String clientId,
            @Value("${microsoft.client-secret:}") String clientSecret,
            @Value("${microsoft.tenant-id:common}") String tenantId,
            @Value("${microsoft.redirect-uri:http://localhost:8080/oauth/outlook/callback}") String redirectUri,
            @Value("${token.encryption-key:}") String encryptionKey) {
        this.json=json;
        this.http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.clientId=clientId;
        this.clientSecret=clientSecret;
        this.tenantId=tenantId;
        this.redirectUri=redirectUri;
        this.encryptionKey=encryptionKey;
    }

    public boolean configured(){return !clientId.isBlank()&&!clientSecret.isBlank()&&!encryptionKey.isBlank();}

    @Override public String provider(){return "OUTLOOK";}
    @Override public String authorizationUrl(String state,String codeChallenge){
        if(!configured()) throw new IllegalStateException("Microsoft OAuth is not configured");
        String scope="openid profile offline_access email Mail.ReadWrite";
        return "https://login.microsoftonline.com/"+encode(tenantId)+"/oauth2/v2.0/authorize"
            +"?client_id="+encode(clientId)
            +"&response_type=code"
            +"&redirect_uri="+encode(redirectUri)
            +"&response_mode=query"
            +"&scope="+encode(scope)
            +"&state="+encode(state)
            +"&code_challenge="+encode(codeChallenge)
            +"&code_challenge_method=S256";
    }
    @Override public Map<String,Object> exchangeAuthorizationCode(String code,String codeVerifier){
        if(!configured()) throw new IllegalStateException("Microsoft OAuth is not configured");
        String form="client_id="+encode(clientId)
            +"&client_secret="+encode(clientSecret)
            +"&code="+encode(code)
            +"&redirect_uri="+encode(redirectUri)
            +"&grant_type=authorization_code"
            +"&code_verifier="+encode(codeVerifier);
        JsonNode token=json.readTree(post("https://login.microsoftonline.com/"+encode(tenantId)+"/oauth2/v2.0/token",form,"application/x-www-form-urlencoded"));
        if(token.get("access_token")==null) throw new IllegalStateException("Microsoft did not return an access token");
        JsonNode me=get("https://graph.microsoft.com/v1.0/me",token.get("access_token").asString());
        String email=me.get("mail")==null||me.get("mail").isNull()||me.get("mail").asString().isBlank()
            ?(me.get("userPrincipalName")==null?"":me.get("userPrincipalName").asString())
            :me.get("mail").asString();
        long expires=System.currentTimeMillis()+token.get("expires_in").asLong(3600)*1000L;
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("accountKey","outlook-"+email.toLowerCase(Locale.ROOT));
        out.put("email",email);
        out.put("access",encrypt(token.get("access_token").asString()));
        out.put("refresh",token.get("refresh_token")==null||token.get("refresh_token").isNull()?null:encrypt(token.get("refresh_token").asString()));
        out.put("expires",new java.sql.Timestamp(expires).toLocalDateTime());
        out.put("scopes",json.writeValueAsString(List.of("openid","profile","offline_access","email","Mail.ReadWrite")));
        out.put("status","CONNECTED");
        return out;
    }

    @Override public Map<String,Object> prepareAccount(Map<String,Object> account){
        if("DEMO".equalsIgnoreCase(String.valueOf(account.get("mode")))) return account;
        Object expiresRaw=account.get("tokenExpiresAt");
        LocalDateTime expires=expiresRaw instanceof java.sql.Timestamp t?t.toLocalDateTime():expiresRaw instanceof LocalDateTime l?l:null;
        if(expires!=null&&expires.isAfter(LocalDateTime.now().plusMinutes(5))) return account;
        if(!configured()) throw new IllegalStateException("Microsoft OAuth is not configured");
        Object refresh=account.get("encryptedRefreshToken");
        if(refresh==null||String.valueOf(refresh).isBlank()) throw new IllegalStateException("Microsoft reauthorization is required");
        String form="client_id="+encode(clientId)
            +"&client_secret="+encode(clientSecret)
            +"&refresh_token="+encode(decrypt(String.valueOf(refresh)))
            +"&grant_type=refresh_token"
            +"&scope="+encode("openid profile offline_access email Mail.ReadWrite");
        JsonNode token=json.readTree(post("https://login.microsoftonline.com/"+encode(tenantId)+"/oauth2/v2.0/token",form,"application/x-www-form-urlencoded"));
        if(token.get("access_token")==null) throw new IllegalStateException("Microsoft token refresh failed");
        Map<String,Object> result=new LinkedHashMap<>(account);
        result.put("encryptedAccessToken",encrypt(token.get("access_token").asString()));
        result.put("encryptedRefreshToken",token.get("refresh_token")==null||token.get("refresh_token").isNull()?refresh:encrypt(token.get("refresh_token").asString()));
        result.put("tokenExpiresAt",new java.sql.Timestamp(System.currentTimeMillis()+token.get("expires_in").asLong(3600)*1000L).toLocalDateTime());
        result.put("accessToken",token.get("access_token").asString());
        return result;
    }

    @Override public DraftResult createDraft(Map<String,Object> account, Map<String,Object> draft, List<Attachment> attachments){
        if("DEMO".equalsIgnoreCase(String.valueOf(account.get("mode")))) {
            if(!String.valueOf(draft.getOrDefault("to","")).isBlank() && (String.valueOf(draft.get("to")).contains("\r")||String.valueOf(draft.get("to")).contains("\n"))) throw new IllegalArgumentException("Invalid recipient header");
            List<String> ids=new ArrayList<>();for(Attachment a:attachments)ids.add("demo-attachment-"+a.id());
            return new DraftResult("demo-outlook-draft-"+UUID.randomUUID(),ids);
        }
        if(!configured()) throw new IllegalStateException("Microsoft OAuth is not configured");
        Object accessRaw=account.get("accessToken");
        String access=accessRaw==null||String.valueOf(accessRaw).isBlank()?decrypt(String.valueOf(account.get("encryptedAccessToken"))):String.valueOf(accessRaw);
        validateHeaders(draft);
        Map<String,Object> body=new LinkedHashMap<>();
        body.put("subject",String.valueOf(draft.getOrDefault("subject","")));
        Map<String,Object> content=new LinkedHashMap<>();
        content.put("contentType",looksHtml(draft)?"HTML":"Text");
        content.put("content",String.valueOf(draft.getOrDefault("body","")));
        body.put("body",content);
        body.put("toRecipients",recipients(draft,"to"));
        body.put("ccRecipients",recipients(draft,"cc"));
        body.put("bccRecipients",recipients(draft,"bcc"));
        JsonNode created=json.readTree(postJson("https://graph.microsoft.com/v1.0/me/messages",access,json.writeValueAsString(body)));
        if(created.get("id")==null) throw new GraphDraftException(null,"Microsoft did not return a draft ID");
        String externalId=created.get("id").asString();
        List<String> attachmentIds=new ArrayList<>();
        try{
            for(Attachment attachment:attachments){
                Map<String,Object> payload=new LinkedHashMap<>();
                payload.put("@odata.type","#microsoft.graph.fileAttachment");
                payload.put("name",attachment.filename());
                payload.put("contentBytes",Base64.getEncoder().encodeToString(attachment.content()));
                JsonNode added=json.readTree(postJson("https://graph.microsoft.com/v1.0/me/messages/"+encodePath(externalId)+"/attachments",access,json.writeValueAsString(payload)));
                attachmentIds.add(added.get("id")==null?"":added.get("id").asString());
            }
            return new DraftResult(externalId,attachmentIds);
        }catch(RuntimeException ex){throw new GraphDraftException(externalId,ex.getMessage());}
    }

    public static class GraphDraftException extends RuntimeException {
        private final String externalDraftId;
        public GraphDraftException(String externalDraftId,String message){super(message);this.externalDraftId=externalDraftId;}
        public String externalDraftId(){return externalDraftId;}
    }

    private void validateHeaders(Map<String,Object> draft){
        if(!String.valueOf(draft.getOrDefault("to","")).isBlank() && (String.valueOf(draft.get("to")).contains("\r")||String.valueOf(draft.get("to")).contains("\n"))) throw new IllegalArgumentException("Invalid recipient header");
        for(String key:List.of("cc","bcc"))if(String.valueOf(draft.getOrDefault(key,"")).contains("\r")||String.valueOf(draft.getOrDefault(key,"")).contains("\n"))throw new IllegalArgumentException("Invalid recipient header");
        for(String key:List.of("to","cc","bcc"))for(String email:String.valueOf(draft.getOrDefault(key,"")).split("[,;]"))if(!email.trim().isEmpty()&&!email.trim().matches("^[^\\s<>]+@[^\\s<>]+\\.[^\\s<>]+$"))throw new IllegalArgumentException("Invalid email address");
    }
    private boolean looksHtml(Map<String,Object> draft){return String.valueOf(draft.getOrDefault("body","")).matches("(?s).*<(p|br|div|table|b|i|strong|a)[ >].*");}
    private List<Map<String,Object>> recipients(Map<String,Object> draft,String key){List<Map<String,Object>> result=new ArrayList<>();for(String email:String.valueOf(draft.getOrDefault(key,"")).split("[,;]")){email=email.trim();if(email.isEmpty())continue;Map<String,Object> address=new LinkedHashMap<>();Map<String,Object> value=new LinkedHashMap<>();value.put("address",email);address.put("emailAddress",value);result.add(address);}return result;}
    private String encode(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8).replace("+","%20");}
    private String encodePath(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8).replace("+","%20");}
    private String post(String uri,String body,String contentType){try{HttpRequest request=HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(30)).header("Content-Type",contentType).POST(HttpRequest.BodyPublishers.ofString(body)).build();HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));if(response.statusCode()<200||response.statusCode()>299)throw new IllegalStateException("Microsoft OAuth/Graph HTTP "+response.statusCode());return response.body();}catch(Exception e){if(e instanceof RuntimeException r)throw r;throw new IllegalStateException("Microsoft API connection failed",e);}}
    private JsonNode get(String uri,String access){try{HttpRequest request=HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(30)).header("Authorization","Bearer "+access).GET().build();HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));if(response.statusCode()<200||response.statusCode()>299)throw new IllegalStateException("Microsoft Graph HTTP "+response.statusCode());return json.readTree(response.body());}catch(Exception e){if(e instanceof RuntimeException r)throw r;throw new IllegalStateException("Microsoft Graph connection failed",e);}}
    private String postJson(String uri,String access,String body){try{HttpRequest request=HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(30)).header("Authorization","Bearer "+access).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));if(response.statusCode()<200||response.statusCode()>299)throw new IllegalStateException("Microsoft Graph HTTP "+response.statusCode());return response.body();}catch(Exception e){if(e instanceof RuntimeException r)throw r;throw new IllegalStateException("Microsoft Graph connection failed",e);}}
    private String encrypt(String plain){try{byte[] iv=new byte[12];new SecureRandom().nextBytes(iv);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,secret(),new GCMParameterSpec(128,iv));byte[] encrypted=cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));byte[] output=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,output,0,iv.length);System.arraycopy(encrypted,0,output,iv.length,encrypted.length);return "v1:"+Base64.getEncoder().encodeToString(output);}catch(Exception e){throw new IllegalStateException("Token encryption failed",e);}}
    private String decrypt(String value){try{if(value.startsWith("v1:"))value=value.substring(3);byte[] input=Base64.getDecoder().decode(value);byte[] iv=Arrays.copyOfRange(input,0,12);byte[] encrypted=Arrays.copyOfRange(input,12,input.length);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,secret(),new GCMParameterSpec(128,iv));return new String(cipher.doFinal(encrypted),StandardCharsets.UTF_8);}catch(Exception e){throw new IllegalStateException("Stored token could not be decrypted; reauthorization is required",e);}}
    private SecretKey secret(){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(encryptionKey.getBytes(StandardCharsets.UTF_8));return new SecretKeySpec(digest,"AES");}catch(Exception e){throw new IllegalStateException(e);}}
}
