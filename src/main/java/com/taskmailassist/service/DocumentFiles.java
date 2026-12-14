package com.taskmailassist.service;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.stream.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class DocumentFiles {
    static final int LIMIT=2*1024*1024;
    public static final Map<String,String> MIME=Map.of(
        "xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "docx","application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "pdf","application/pdf","txt","text/plain","csv","text/csv","png","image/png","jpg","image/jpeg","jpeg","image/jpeg");
    static ResponseStatusException invalid(String reason){return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);}
    public record File(String name,String format,byte[] bytes){}
    public File read(MultipartFile upload) throws IOException {
        String name=upload.getOriginalFilename();
        if(name==null || name.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])([.].*)?") || name.length()>160 || name.contains("..") || name.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*"))
            throw invalid("Invalid filename");
        String format=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        String mime=Objects.toString(upload.getContentType(),"application/octet-stream").split(";")[0];
        if(!MIME.containsKey(format) || !(MIME.get(format).equalsIgnoreCase(mime)||mime.equals("application/octet-stream")||format.equals("csv")&&Set.of("application/vnd.ms-excel","text/plain").contains(mime))) throw invalid("Unsupported file type");
        if(upload.getSize()>LIMIT)throw invalid("Maximum file size is 2 MiB");
        byte[] bytes;
        try(var stream=upload.getInputStream()){bytes=stream.readNBytes(LIMIT+1);}
        if(bytes.length==0||bytes.length>LIMIT)throw invalid("Invalid file size");
        switch(format){
            case "xlsx","docx" -> office(bytes,format);
            case "pdf" -> {String text=new String(bytes,StandardCharsets.ISO_8859_1);if(!text.startsWith("%PDF-")||!text.stripTrailing().endsWith("%%EOF")||!text.contains("startxref"))throw invalid("Invalid PDF");}
            case "png","jpg","jpeg" -> {try(var input=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))){
                var readers=ImageIO.getImageReaders(input);if(!readers.hasNext())throw invalid("Invalid image");
                var reader=readers.next();try{reader.setInput(input);if(!reader.getFormatName().equalsIgnoreCase(format.equals("jpg")?"jpeg":format)||(long)reader.getWidth(0)*reader.getHeight(0)>4_000_000)throw invalid("Invalid image format or dimensions");reader.read(0);}finally{reader.dispose();}
            }}
            default -> {String value=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
                if(value.chars().anyMatch(c->c<32&&c!=9&&c!=10&&c!=13)||value.stripLeading().startsWith("#!"))throw invalid("Invalid text file");}
        }
        return new File(name,format,bytes);
    }
    static void office(byte[] bytes,String format) throws IOException {
        Set<String> entries=new HashSet<>();int total=0;
        try(var zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                String path=entry.getName().toLowerCase(Locale.ROOT);
                if(!entries.add(path)||entries.size()>256||path.contains("..")||path.contains("\\")||path.startsWith("/")||path.contains("externallinks/")||path.contains("embeddings/")||path.contains("activex/")||path.endsWith(".bin")||path.contains("connections.xml")||path.contains("querytables/"))throw invalid("Unsupported Office package part");
                byte[] part=zip.readNBytes(4*LIMIT+1);total+=part.length;
                if(part.length>2*LIMIT||total>4*LIMIT)throw invalid("Expanded Office file too large");
                if(path.endsWith(".rels")||path.endsWith(".xml")) inspectXml(part);
            }
        }
        if(!entries.contains("[content_types].xml")||!entries.contains(format.equals("xlsx")?"xl/workbook.xml":"word/document.xml"))throw invalid("Office format mismatch");
    }
    private static void inspectXml(byte[] bytes){
        XMLInputFactory factory=XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD,false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES,false);
        try{var reader=factory.createXMLStreamReader(new ByteArrayInputStream(bytes));int depth=0,nodes=0;
            while(reader.hasNext()){int event=reader.next();
                if(event==XMLStreamConstants.DTD)throw invalid("DTD is unsupported");
                if(event==XMLStreamConstants.END_ELEMENT)depth--;
                if(event!=XMLStreamConstants.START_ELEMENT)continue;
                if(++depth>100||++nodes>80000)throw invalid("Document too complex");
                for(int i=0;i<reader.getAttributeCount();i++){
                    String value=reader.getAttributeValue(i).toLowerCase(Locale.ROOT);
                    if(value.contains("macroenabled")||value.contains("vbaproject")||reader.getAttributeLocalName(i).equals("TargetMode")&&value.equals("external"))throw invalid("Macros and external relationships are unsupported");
                }
                if(Set.of("fldSimple","instrText","altChunk","object","externalReference").contains(reader.getLocalName()))throw invalid("Unsupported active document field");
                if(reader.getLocalName().equals("f")){String formula=reader.getElementText();depth--;if(formula.matches("(?is).*(\\[|\\||https?:|WEBSERVICE\\s*\\(|HYPERLINK\\s*\\(|RTD\\s*\\().*"))throw invalid("External formula is unsupported");}
            }reader.close();
        }catch(XMLStreamException e){throw invalid("Malformed Office XML");}
    }
}
