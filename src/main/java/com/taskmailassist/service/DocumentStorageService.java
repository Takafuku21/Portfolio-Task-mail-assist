package com.taskmailassist.service;

import java.util.*;
import java.io.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.mapper.Phase5Mapper;
import static com.taskmailassist.service.DocumentFiles.invalid;

@Service @RequiredArgsConstructor
public class DocumentStorageService {
    private final DocumentMapper db;
    private final DocumentTemplateService templates;
    private final DocumentFiles files;
    private final Phase5Mapper mail;
    private final tools.jackson.databind.json.JsonMapper json;
    private final Phase5Service messages;
    private final WorkspaceAccessService access;

    @Transactional
    public void attach(String ws,String draft,String id){
        access.requireWrite(ws);
        templates.lock(ws);
        String party=db.draftRecipient(ws,draft);
        if(party==null||!party.equals(db.recipient(ws,id)))throw invalid("Draft and document must have the same registered recipient");
        checkAddress(ws,draft,party);
        var links=db.attachments(ws,draft);
        if(links.stream().anyMatch(m->id.equals(m.get("id"))))return;
        if(links.size()>=10)throw invalid("Maximum 10 attachments");
        db.attach(ws,draft,id);
    }
    private void checkAddress(String ws,String draft,String party){
        var saved=json.readTree(mail.draftPayload(ws,draft));
        var expected=Objects.toString(messages.contact(ws,party).get("email"),"");
        if(expected.isBlank()||!expected.equalsIgnoreCase(saved.path("to").asString(""))||saved.path("kind").asString("email").equals("line"))
            throw invalid("Confirm the draft address against the registered contact before attaching");
    }
    @Transactional(rollbackFor=Exception.class)
    public void upload(String ws,String draft,List<MultipartFile> uploads)throws IOException{
        access.requireWrite(ws);
        templates.lock(ws);String party=db.draftRecipient(ws,draft);
        if(party==null||uploads.isEmpty()||uploads.size()+db.attachments(ws,draft).size()>10)throw invalid("Select a registered recipient and up to 10 files");
        for(var upload:uploads){
            var file=files.read(upload);
            if(List.of("xlsx","docx").contains(file.format()))templates.inspect(file);
            var row=new HashMap<String,Object>();String id=UUID.randomUUID().toString();
            row.put("ws",ws);row.put("id",id);row.put("name",id+"_"+file.name());row.put("recipient",party);
            row.put("format",file.format());row.put("bytes",file.bytes());row.put("size",file.bytes().length);row.put("snapshot","{}");db.store(row);attach(ws,draft,id);
        }
    }
    @Transactional
    public String newDraft(String ws,String id){
        access.requireWrite(ws);
        templates.lock(ws);String party=db.recipient(ws,id);if(party==null)throw invalid("Unknown document");
        var contact=messages.contact(ws,party);String to=Objects.toString(contact.get("email"),"");
        if(to.isBlank())throw invalid("Recipient email required");
        var draft=messages.saveDraft(ws,"",Map.of("recipientId",party,"to",to,"body","","subject",db.download(ws,id).get("filename"),"kind","email","language",contact.getOrDefault("language","ja")));
        String draftId=draft.get("id").toString();attach(ws,draftId,id);return draftId;
    }
}
