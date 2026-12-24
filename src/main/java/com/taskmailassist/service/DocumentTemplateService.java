package com.taskmailassist.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.model.DocumentSpec;
import com.taskmailassist.model.DocumentSpec.Binding;
import static com.taskmailassist.service.DocumentFiles.invalid;

@Service
public class DocumentTemplateService {
    private final DocumentMapper db;
    private final ExcelDocumentService excel;
    private final WordDocumentService word;
    private final JsonMapper json;
    private final WorkspaceAccessService access;

    public DocumentTemplateService(DocumentMapper db,ExcelDocumentService excel,WordDocumentService word,JsonMapper json,WorkspaceAccessService access){this.db=db;this.excel=excel;this.word=word;this.json=json;this.access=access;}
    public void lock(String ws){access.requireRead(ws);if(db.lock(ws)==null)throw invalid("Unknown workspace");}
    public Map<String,Object> inspect(DocumentFiles.File file)throws IOException{
        try{return switch(file.format()){
            case "xlsx" -> Map.of("sheets",excel.sheets(file.bytes()));
            case "docx" -> Map.of("tokens",word.tokens(file.bytes()));
            default -> throw invalid("Select an XLSX or DOCX file");
        };}catch(IOException|org.apache.poi.ooxml.POIXMLException e){throw invalid("Invalid Office document");}
    }
    @Transactional(rollbackFor=Exception.class)
    public String save(String ws,String id,Integer expected,DocumentSpec s,DocumentFiles.File file)throws IOException{
        access.requireWrite(ws);
        lock(ws);
        boolean fresh=id==null;
        if(fresh)id=UUID.randomUUID().toString();
        int v=fresh?0:current(ws,id);
        if(!fresh&&!Objects.equals(expected,v))throw invalid("Template changed. Reload the latest revision.");
        if(s==null||json.writeValueAsBytes(s).length>65536)throw invalid("Configuration exceeds 64 KiB");
        if(s.name()==null||s.name().isBlank()||s.name().length()>180||!("ja".equals(s.language())||"en".equals(s.language()))||s.bindings()==null||s.bindings().size()>100||s.maxLines()<1||s.maxLines()>200)throw invalid("Invalid template settings");
        if(s.category()!=null&&!s.category().isEmpty()&&db.categories(ws).stream().noneMatch(c->s.category().equals(c.get("id"))))throw invalid("Unknown category");
        Set<String> targets=new HashSet<>();
        for(var b:s.bindings())if(b==null||b.target()==null||b.target().isBlank()||!targets.add(b.target())||b.source()==null||b.source().isBlank())throw invalid("Every mapping needs a unique destination and source");
        if(file==null){if(fresh)throw invalid("File required");var prev=db.revisionAt(ws,id,v);file=new DocumentFiles.File("",(String)prev.get("format"),(byte[])prev.get("content"));}
        inspect(file);
        if(fresh)db.create(ws,id,s);else db.edit(ws,id,s);
        db.revision(ws,id,v+1,json.writeValueAsString(s),file.format(),file.bytes());return id;
    }
    public int current(String ws,String id){var v=db.version(ws,id);if(v==null)throw invalid("Unknown template");return v;}
    @Transactional(rollbackFor=Exception.class)
    public List<Map<String,Object>> library(String ws)throws IOException{
        lock(ws);
        if(db.ever(ws,"sample-1-ja")==0){
            String[] rows=new ClassPathResource("portfolio-documents/catalog.txt").getContentAsString(StandardCharsets.UTF_8).strip().split("\\R");
            for(int i=0;i<rows.length;i++)for(String lang:List.of("ja","en")){
                String key=(i+1)+"-"+lang,id="sample-"+key;
                String name=rows[i].split("\\|")[lang.equals("ja")?0:1];String format=new ClassPathResource("portfolio-documents/"+key+".xlsx").exists()?"xlsx":"docx";
                boolean x=format.equals("xlsx");
                List<Binding> bindings=new ArrayList<>();
                bindings.add(binding(x?"B2":"number","number",false));
                bindings.add(binding(x?"B3":"party","party:recipient.companyName",false));
                bindings.add(binding(x?"A6":"item","taskId",true));
                if(x){bindings.add(binding("B6","calc:amount",true));bindings.add(binding("B7","calc:total",false));}
                var spec=new DocumentSpec(name,"",lang,false,i,"SAMPLE / 架空の書類。正式使用前に確認してください。","Form","{{type}}_{{number}}",bindings,100,"","","",null);
                db.create(ws,id,spec);
                db.revision(ws,id,1,json.writeValueAsString(spec),format,new ClassPathResource("portfolio-documents/"+key+"."+format).getContentAsByteArray());
            }
            if(db.demoOwned(ws)>0) {
                for(String lang:List.of("ja","en")) for(var sample:DemoDocumentSamples.create(lang)) {
                    db.create(ws,sample.id(),sample.spec());
                    db.revision(ws,sample.id(),1,json.writeValueAsString(sample.spec()),sample.format(),sample.content());
                }
            }
        }
        return db.templates(ws);
    }
    private Binding binding(String target,String source,boolean detail){return new Binding(target,source,detail,false,"","","");}
    @Transactional(rollbackFor=Exception.class)
    public String duplicate(String ws,String id)throws IOException{
        lock(ws);var old=db.revisionAt(ws,id,current(ws,id));var s=json.readValue((String)old.get("config"),DocumentSpec.class);
        String category=db.templates(ws).stream().filter(v->id.equals(v.get("id"))).map(v->Objects.toString(v.get("category"),"")).findFirst().orElse("");
        var copy=new DocumentSpec(s.name()+" (copy)",category,s.language(),false,s.position(),s.note(),s.sheet(),s.filename(),s.bindings(),s.maxLines(),s.sortColumn(),s.groupColumn(),s.recipientColumn(),s.money());
        return save(ws,null,null,copy,new DocumentFiles.File("",(String)old.get("format"),(byte[])old.get("content")));
    }
}
