package com.taskmailassist.service;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.springframework.stereotype.Service;
import com.taskmailassist.model.DocumentSpec;
import static com.taskmailassist.service.DocumentFiles.invalid;

@Service
public class WordDocumentService {
    private static final Pattern TOKEN=Pattern.compile("\\{\\{([^{}]+)}}");
    public Set<String> tokens(byte[] file)throws IOException{
        try(var doc=new XWPFDocument(new ByteArrayInputStream(file))){
            Set<String> keys=new LinkedHashSet<>();
            for(var part:parts(doc)) collect(part,keys);
            return keys;
        }
    }
    private List<IBody> parts(XWPFDocument doc){
        List<IBody> all=new ArrayList<>();all.add(doc);all.addAll(doc.getHeaderList());all.addAll(doc.getFooterList());return all;
    }
    private void collect(IBody part,Set<String> keys){
        for(var p:part.getParagraphs())TOKEN.matcher(p.getText()).results().forEach(m->keys.add(m.group(1)));
        for(var t:part.getTables())for(var row:t.getRows())for(var c:row.getTableCells())collect(c,keys);
    }
    public byte[] render(byte[] file,DocumentSpec spec,List<Map<String,String>> lines)throws IOException{
        Set<String> details=new HashSet<>();spec.bindings().stream().filter(DocumentSpec.Binding::detail).forEach(b->details.add(b.target()));
        try(var doc=new XWPFDocument(new ByteArrayInputStream(file));var out=new ByteArrayOutputStream()){
            for(var part:parts(doc)){
                for(var p:part.getParagraphs())replace(p,lines.get(0));
                for(var table:part.getTables()){
                    for(int r=table.getNumberOfRows()-1;r>=0;r--){
                        var row=table.getRow(r);Set<String> keys=new HashSet<>();row.getTableCells().forEach(c->collect(c,keys));
                        int count=Collections.disjoint(keys,details)?1:lines.size();
                        for(int i=count-1;i>=0;i--){
                            var copy=i==0?row:new XWPFTableRow((CTRow)row.getCtRow().copy(),table);
                            for(var cell:copy.getTableCells()){
                                if(!cell.getTables().isEmpty())throw invalid("Nested Word tables are unsupported");
                                for(var p:cell.getParagraphs())replace(p,lines.get(i));
                            }
                            if(i>0)table.addRow(copy,r+1);
                        }
                    }
                }
            }
            doc.write(out);return out.toByteArray();
        }
    }
    private void replace(XWPFParagraph p,Map<String,String> values){
        var runs=p.getRuns();StringBuilder text=new StringBuilder();int[] starts=new int[runs.size()+1];
        for(int i=0;i<runs.size();i++){starts[i]=text.length();text.append(runs.get(i).text());}starts[runs.size()]=text.length();
        var hits=TOKEN.matcher(text).results().toList();
        for(int h=hits.size()-1;h>=0;h--){
            var hit=hits.get(h);String value=values.get(hit.group(1));if(value==null)throw invalid("Unmapped Word placeholder: "+hit.group(1));
            for(int i=runs.size()-1;i>=0;i--){
                int from=Math.max(hit.start(),starts[i]),to=Math.min(hit.end(),starts[i+1]);if(from>=to)continue;
                var run=runs.get(i);if(run.getCTR().sizeOfTArray()!=1||!run.text().equals(run.getText(0)))throw invalid("Unsupported complex Word run");
                String current=run.text();
                if(value.startsWith("data:image/")&&from==hit.start()){
                    if(!text.toString().equals(hit.group()))throw invalid("Put logo placeholders in a separate paragraph");
                    var logo=DocumentLogo.read(value);
                    try{run.addPicture(new ByteArrayInputStream(logo.bytes()),logo.type(),"logo",
                            org.apache.poi.util.Units.toEMU(72),org.apache.poi.util.Units.toEMU(48));}
                    catch(Exception e){throw invalid("Cannot insert contact logo");}
                    value="";
                }
                run.setText(current.substring(0,from-starts[i])+(from==hit.start()?value:"")+current.substring(to-starts[i]),0);
            }
        }
    }
}
