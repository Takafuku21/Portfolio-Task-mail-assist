package com.taskmailassist.web;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.service.*;
import com.taskmailassist.model.DocumentSpec;
import tools.jackson.databind.json.JsonMapper;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/workspaces/{ws}/documents")
public class DocumentController {
    private final DocumentMapper db;
    private final DocumentTemplateService templates;
    private final DocumentGenerationService generation;
    private final DocumentStorageService storage;
    private final DocumentFiles files;
    private final JsonMapper json;

    @GetMapping("/templates") public Object library(@PathVariable String ws)throws IOException{return templates.library(ws);}
    @PostMapping("/inspect") public Object inspect(@PathVariable String ws,@RequestParam MultipartFile file)throws IOException{return templates.inspect(files.read(file));}
    @PostMapping("/templates") public Object save(@PathVariable String ws,@RequestParam String config,@RequestParam(required=false) String id,@RequestParam(required=false) Integer version,@RequestParam(required=false) MultipartFile file)throws IOException{
        return Map.of("id",templates.save(ws,id,version,json.readValue(config,DocumentSpec.class),file==null?null:files.read(file)));
    }
    @PostMapping("/templates/{id}/copy") public Object copy(@PathVariable String ws,@PathVariable String id)throws IOException{return Map.of("id",templates.duplicate(ws,id));}
    @DeleteMapping("/templates/{id}") public void remove(@PathVariable String ws,@PathVariable String id){db.remove(ws,id);}
    private Map<String,Object> revision(String ws,String id,Integer v){var r=db.revisionAt(ws,id,v==null?templates.current(ws,id):v);if(r==null)throw new NoSuchElementException();return r;}
    @GetMapping("/templates/{id}") public Object config(@PathVariable String ws,@PathVariable String id,@RequestParam(required=false) Integer version){return json.readTree((String)revision(ws,id,version).get("config"));}
    @GetMapping("/templates/{id}/file") public ResponseEntity<byte[]> templateFile(@PathVariable String ws,@PathVariable String id,@RequestParam(required=false) Integer version){var r=revision(ws,id,version);return binary(r,"template."+r.get("format"));}
    @GetMapping("/categories") public Object categories(@PathVariable String ws){return db.categories(ws);}
    @PostMapping("/categories") public void category(@PathVariable String ws,@RequestParam String name,@RequestParam(required=false) String id){if(name.isBlank()||name.length()>150)throw new IllegalArgumentException();if(id==null)db.addCategory(ws,UUID.randomUUID().toString(),name);else db.renameCategory(ws,id,name);}
    @Transactional @DeleteMapping("/categories/{id}") public void deleteCategory(@PathVariable String ws,@PathVariable String id){db.clearCategory(ws,id);db.deleteCategory(ws,id);}
    @PostMapping("/preview") public Object preview(@PathVariable String ws,@RequestBody DocumentSpec.Request request)throws Exception{return generation.build(ws,request,false);}
    @PostMapping("/generate") public Object generate(@PathVariable String ws,@RequestBody DocumentSpec.Request request)throws Exception{return generation.build(ws,request,true);}
    @GetMapping public Object history(@PathVariable String ws){return db.history(ws);}
    @GetMapping("/{id}/snapshot") public Object snapshot(@PathVariable String ws,@PathVariable String id){String s=db.snapshot(ws,id);if(s==null)throw new NoSuchElementException();return json.readTree(s);}
    @GetMapping("/{id}/file") public ResponseEntity<byte[]> file(@PathVariable String ws,@PathVariable String id){var r=db.download(ws,id);if(r==null)throw new NoSuchElementException();return binary(r,(String)r.get("filename"));}
    private ResponseEntity<byte[]> binary(Map<String,Object> r,String filename){return ResponseEntity.ok().contentType(MediaType.parseMediaType(DocumentFiles.MIME.get(r.get("format")))).header("X-Content-Type-Options","nosniff").header("Cache-Control","no-store").header("Content-Disposition",ContentDisposition.attachment().filename(filename,StandardCharsets.UTF_8).build().toString()).body((byte[])r.get("content"));}
    @DeleteMapping("/{id}") public void delete(@PathVariable String ws,@PathVariable String id){db.delete(ws,id);}
    @Transactional @PostMapping("/{id}/copy") public Object copyDocument(@PathVariable String ws,@PathVariable String id){
        templates.lock(ws);var row=db.download(ws,id);if(row==null)throw new NoSuchElementException();
        String copy=UUID.randomUUID().toString();db.copyDocument(ws,id,copy,"Copy_"+copy+"."+row.get("format"));return Map.of("id",copy);
    }
    @PostMapping("/{id}/archive") public void archive(@PathVariable String ws,@PathVariable String id){db.archive(ws,id);}
    @PostMapping("/{id}/draft") public Object draft(@PathVariable String ws,@PathVariable String id){return Map.of("id",storage.newDraft(ws,id));}
    @GetMapping("/drafts/{draft}/files") public Object attachments(@PathVariable String ws,@PathVariable String draft){return db.attachments(ws,draft);}
    @PutMapping("/drafts/{draft}/files/{id}") public void attach(@PathVariable String ws,@PathVariable String draft,@PathVariable String id){storage.attach(ws,draft,id);}
    @DeleteMapping("/drafts/{draft}/files/{id}") public void detach(@PathVariable String ws,@PathVariable String draft,@PathVariable String id){db.detach(ws,draft,id);}
    @PostMapping("/drafts/{draft}/files") public void upload(@PathVariable String ws,@PathVariable String draft,@RequestParam List<MultipartFile> files)throws IOException{storage.upload(ws,draft,files);}
    @ExceptionHandler({NoSuchElementException.class}) @ResponseStatus(HttpStatus.NOT_FOUND) public void missing(){}
    @ExceptionHandler({IllegalArgumentException.class,IOException.class,java.time.DateTimeException.class,org.apache.poi.ooxml.POIXMLException.class,tools.jackson.core.JacksonException.class}) @ResponseStatus(HttpStatus.BAD_REQUEST) public Map<String,String> invalid(){return Map.of("message","Invalid document, mapping or value");}
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class) public ResponseEntity<?> reason(org.springframework.web.server.ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",Objects.toString(e.getReason(),"Invalid request")));}
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class) @ResponseStatus(HttpStatus.CONFLICT) public Map<String,String> conflict(){return Map.of("message","Duplicate number, filename or invalid reference");}
}
