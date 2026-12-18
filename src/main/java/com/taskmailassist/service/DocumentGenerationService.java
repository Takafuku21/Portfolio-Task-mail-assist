package com.taskmailassist.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.model.*;
import com.taskmailassist.model.DocumentSpec.*;
import static com.taskmailassist.service.DocumentFiles.invalid;

@Service @RequiredArgsConstructor
public class DocumentGenerationService {
    private final DocumentMapper db;
    private final DocumentTemplateService templates;
    private final TaskService tasks;
    private final WorkspaceService workspaces;
    private final Phase5Service contacts;
    private final ExcelDocumentService excel;
    private final WordDocumentService word;
    private final JsonMapper json;
    private final WorkspaceAccessService access;

    public record Group(String key,String recipient,String company,String number,List<String> tasks,List<Map<String,String>> lines,String filename){}
    public record Preview(List<Group> groups,List<String> warnings,String confirmation){}
    private static final Pattern FIELD=Pattern.compile("\\{\\{([^{}]+)}}");

    @Transactional(rollbackFor=Exception.class)
    public Object build(String ws,Request request,boolean save)throws Exception{
        if(save)access.requireWrite(ws);else access.requireRead(ws);
        templates.lock(ws);
        int version=templates.current(ws,request.templateId());
        var revision=db.revisionAt(ws,request.templateId(),version);
        var spec=json.readValue((String)revision.get("config"),DocumentSpec.class);
        if(request.taskIds()==null||request.taskIds().isEmpty()||request.taskIds().size()>200||new HashSet<>(request.taskIds()).size()!=request.taskIds().size())throw invalid("Select 1–200 distinct tasks");
        var columns=workspaces.columns(ws);
        Set<String> ids=new HashSet<>();columns.forEach(c->ids.add(c.id()));
        for(var binding:spec.bindings())if(binding.source().startsWith("col:")&&!ids.contains(binding.source().substring(4)))
            throw invalid("Missing column: "+binding.source().substring(4));
        var groups=new LinkedHashMap<String,List<TaskResponse>>();
        List<String> boundaries=columns.stream().filter(c->"contact".equals(c.type())).map(WorkspaceColumn::id).toList();
        for(String id:request.taskIds()){
            var task=tasks.detail(ws,id);
            String group=column(spec.groupColumn(),task,ids),party=column(spec.recipientColumn(),task,ids);
            var key=new ArrayList<>(List.of(group,party));
            for(String col:boundaries)key.add(Objects.toString(task.values().get(col),""));
            // With no party identifier each row needs its own recipient confirmation.
            if(group.isBlank()&&party.isBlank()&&key.stream().allMatch(String::isBlank))key.add(id);
            groups.computeIfAbsent(json.writeValueAsString(key),k->new ArrayList<>()).add(task);
        }
        if(groups.size()>25)throw invalid("Maximum 25 documents per batch");
        long previewChars=0;
        List<Group> previews=new ArrayList<>();List<String>warnings=new ArrayList<>();
        String format=(String)revision.get("format");int index=0;
        for(var entry:groups.entrySet()){
            var rows=entry.getValue();if(rows.size()>spec.maxLines())throw invalid("Detail row limit exceeded");
            if(!blank(spec.sortColumn()))rows.sort(Comparator.comparing(t->column(spec.sortColumn(),t,ids)));
            var first=rows.get(0);
            String party=column(spec.recipientColumn(),first,ids);
            if(party.isBlank())party=lookup(request.recipients(),entry.getKey());
            if(party.isBlank()&&groups.size()==1)party=lookup(request.parties(),"recipient");
            var roles=new HashMap<String,Map<String,Object>>();
            if(request.parties()!=null)for(var r:request.parties().entrySet())if(!blank(r.getValue())&&!r.getKey().equals("recipient"))roles.put(r.getKey(),contacts.contact(ws,r.getValue()));
            if(!party.isBlank())roles.put("recipient",contacts.contact(ws,party));
            else warnings.add("Select recipient: "+entry.getKey());
            String number=Objects.toString(request.manualNumber(),"");
            if(number.isBlank()){
                String nonce=lookup(request.inputs(),"batchId");
                if(!nonce.matches("[a-zA-Z0-9-]{8,64}"))throw invalid("A batch ID is required for automatic numbering");
                number="D-"+nonce;
            }
            if(groups.size()>1)number+="-"+(++index);
            if(number.length()>100)throw invalid("Document number too long");
            var amounts=DocumentAmounts.calculate(rows,spec.money());
            List<Map<String,String>> lines=new ArrayList<>();
            for(int i=0;i<rows.size();i++){
                var row=rows.get(i);Map<String,String> line=new TreeMap<>();
                for(var b:spec.bindings()){
                    String value=value(b.source(),row,ids,roles,request,number,amounts.get(i));
                    if(value.isBlank()&&b.required())warnings.add(row.id()+" / "+b.target());
                    if(format.equals("docx")&&!value.isBlank()&&!blank(b.format())){
                        if(b.format().startsWith("date:"))value=LocalDate.parse(value).format(DateTimeFormatter.ofPattern(b.format().substring(5)));
                        if(b.format().startsWith("number:"))value=new java.text.DecimalFormat(b.format().substring(7),java.text.DecimalFormatSymbols.getInstance(Locale.ROOT)).format(DocumentAmounts.decimal(value));
                    }
                    previewChars+=value.length()+Objects.toString(b.prefix(),"").length()+Objects.toString(b.empty(),"").length()+b.target().length();
                    if(previewChars>3_000_000)throw invalid("Preview too large. Select fewer rows or smaller logos.");
                    line.put(b.target(),Objects.toString(b.prefix(),"")+(value.isBlank()?Objects.toString(b.empty(),""):value));
                }
                lines.add(line);
            }
            String company=Objects.toString(roles.getOrDefault("recipient",Map.of()).get("companyName"),"");
            final String docNumber=number;
            String raw=FIELD.matcher(blank(spec.filename())?"{{type}}_{{number}}":spec.filename()).replaceAll(m->Matcher.quoteReplacement(switch(m.group(1)){
                case "type" -> spec.name();case "number" -> docNumber;case "today" -> LocalDate.now().toString();case "company" -> company;
                case "workspace" -> workspaces.list().stream().filter(v->ws.equals(v.id())).findFirst().orElseThrow().name();
                default -> value(m.group(1),first,ids,roles,request,docNumber,amounts.get(0));}));
            raw=raw.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").replace("..","_").strip();
            if(raw.matches("(?i)(CON|NUL|PRN|AUX|COM[1-9]|LPT[1-9])([.].*)?"))raw="_"+raw;
            String filename=(raw.isBlank()?"Document":raw.substring(0,Math.min(raw.length(),150)))+"."+format;
            previews.add(new Group(entry.getKey(),party,company,number,rows.stream().map(TaskResponse::id).toList(),lines,filename));
        }
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(List.of(ws,request.templateId(),version,previews,warnings))));
        if(!save){
            // Exercise the same layout checks as generation before the user confirms.
            for(var g:previews){var original=(byte[])revision.get("content");
                if(format.equals("xlsx"))excel.render(original,spec,g.lines());else word.render(original,spec,g.lines());
            }
            return new Preview(previews,warnings,hash);
        }
        if(!hash.equals(request.confirmation())||previews.stream().anyMatch(g->g.recipient().isBlank()))throw invalid("Review the current preview and select every recipient");
        var result=new ArrayList<String>();
        int batchBytes=0;
        for(var group:previews){
            byte[] source=(byte[])revision.get("content");
            byte[] bytes=format.equals("xlsx")?excel.render(source,spec,group.lines()):word.render(source,spec,group.lines());
            batchBytes+=bytes.length;if(batchBytes>4*DocumentFiles.LIMIT)throw invalid("Generated batch exceeds 8 MiB");
            if(bytes.length>DocumentFiles.LIMIT)throw invalid("Generated document exceeds 2 MiB");
            String id=UUID.randomUUID().toString();
            var data=new HashMap<String,Object>();
            data.put("ws",ws);data.put("id",id);data.put("template",request.templateId());data.put("version",version);data.put("number",group.number());data.put("name",group.filename());data.put("format",format);data.put("size",bytes.length);data.put("recipient",group.recipient());
            data.put("snapshot",json.writeValueAsString(Map.of("group",group,"request",request,"type",spec.name())));data.put("bytes",bytes);db.store(data);result.add(id);
        }
        return result;
    }

    private String value(String key,TaskResponse row,Set<String> ids,Map<String,Map<String,Object>> roles,Request req,String number,Map<String,String> amounts){
        if(key.startsWith("col:"))return column(key.substring(4),row,ids);
        if(key.startsWith("fixed:"))return key.substring(6);
        if(key.startsWith("input:"))return lookup(req.inputs(),key.substring(6));
        if(key.startsWith("party:")){String[] p=key.substring(6).split("\\.",2);if(p.length!=2||!Set.of("companyName","companyCode","contactName","department","address","country","postalCode","phone","email","imageData","note","signature").contains(p[1]))throw invalid("Unsupported party field");return Objects.toString(roles.getOrDefault(p[0],Map.of()).get(p[1]),"");}
        if(key.startsWith("calc:")&&amounts.containsKey(key.substring(5)))return amounts.get(key.substring(5));
        return switch(key){case "number"->number;case "today"->LocalDate.now().toString();case "taskId"->row.id();default->throw invalid("Unknown source: "+key);};
    }
    private static String lookup(Map<String,String> map,String key){return map==null?"":Objects.toString(map.get(key),"");}
    private static boolean blank(String s){return s==null||s.isBlank();}
    private static String column(String key,TaskResponse task,Set<String> ids){if(blank(key))return "";if(!ids.contains(key))throw invalid("Missing column: "+key);return Objects.toString(task.values().get(key),"");}
}
