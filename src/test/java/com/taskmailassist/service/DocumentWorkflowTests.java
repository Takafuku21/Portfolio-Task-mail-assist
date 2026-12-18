package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.*;
import java.io.*;
import java.util.*;
import java.time.LocalDate;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockMultipartFile;
import org.apache.poi.xssf.usermodel.*;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.core.io.ClassPathResource;
import com.taskmailassist.model.*;
import com.taskmailassist.mapper.DocumentMapper;
import com.taskmailassist.model.DocumentSpec.*;
import com.taskmailassist.service.DocumentGenerationService.Preview;

@SpringBootTest @ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
class DocumentWorkflowTests {
    @Autowired WorkspaceService spaces;
    @Autowired Phase5Service messages;
    @Autowired TaskService tasks;
    @Autowired DocumentGenerationService generator;
    @Autowired DocumentTemplateService library;
    @Autowired DocumentStorageService storage;
    @Autowired DocumentMapper db;
    @Autowired DocumentFiles files;
    @Autowired WordDocumentService word;
    @Autowired ExcelDocumentService excel;
    String ws,party;
    @BeforeEach void setup(){
        ws=UUID.randomUUID().toString();
        List<WorkspaceColumnRequest> cols=new ArrayList<>();
        for(String id:List.of("material","customer","qty","price","currency"))
            cols.add(new WorkspaceColumnRequest(id,id,"text",List.of(),false,cols.size(),true));
        spaces.upsert(ws,new WorkspaceRequest("Portfolio","trade",LocalDate.now(),cols));
        party=(String)messages.contacts(ws,null,null).get(0).get("id");
        task("010","MAT-0001","USD",party);task("020","MAT-0002","USD",party);
    }
    void task(String id,String material,String currency,String party){
        tasks.save(ws,id,new TaskWriteRequest(Map.of("material",material,"customer",party,"qty","3","price","1.235","currency",currency)));
    }
    private Binding field(String target,String source,boolean detail){return new Binding(target,source,detail,true,"","","");}
    DocumentSpec spec(){
        return new DocumentSpec("Purchase Order","","en",false,0,"","Form","PO_{{number}}",List.of(
            field("A6","col:material",true),field("B6","calc:amount",true),field("B7","calc:total",false),
            field("B3","party:recipient.companyName",false)),100,"material","customer","customer",
            new Money("qty","price","","currency","USD",2,"HALF_UP","10",false,false,"0","0","0"));
    }
    Request request(String id,List<String> ids,String hash){return new Request(id,ids,Map.of(),Map.of(),Map.of("batchId","12345678"),"",hash);}
    DocumentFiles.File upload(String name,byte[] content)throws IOException{return files.read(new MockMultipartFile("file",name,"application/octet-stream",content));}
    String template()throws IOException{return library.save(ws,null,null,spec(),upload("PO.xlsx",new ClassPathResource("portfolio-documents/2-en.xlsx").getContentAsByteArray()));}
    @Test void xlsxAndDraftWorkflow()throws Exception{
        String id=template();var ids=List.of("010","020");var p=(Preview)generator.build(ws,request(id,ids,""),false);
        assertThat(p.groups()).hasSize(1);
        var docId=((List<?>)generator.build(ws,request(id,ids,p.confirmation()),true)).get(0).toString();
        byte[] bytes=(byte[])db.download(ws,docId).get("content");
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(bytes))){var sheet=book.getSheet("Form");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("MAT-0001");
            assertThat(sheet.getRow(6).getCell(0).getStringCellValue()).isEqualTo("MAT-0002");
            assertThat(sheet.getRow(7).getCell(1).getStringCellValue()).isEqualTo("8.16");
            assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).contains("Demo");
        }
        String copy=library.duplicate(ws,id);library.save(ws,id,1,spec(),null);db.remove(ws,copy);
        assertThat(db.download(ws,docId).get("content")).isEqualTo(bytes);
        String draft=storage.newDraft(ws,docId);storage.attach(ws,draft,docId);
        storage.upload(ws,draft,List.of(new MockMultipartFile("files","memo.txt","text/plain","sample".getBytes())));
        assertThat(db.attachments(ws,draft)).hasSize(2);db.detach(ws,draft,docId);assertThat(db.attachments(ws,draft)).hasSize(1);
        assertThat(db.download("elsewhere",docId)).isNull();
        assertThatThrownBy(()->generator.build(ws,request(id,ids,p.confirmation()),true)).hasMessageContaining("Review");
    }
    @Test void splitAndCurrencyChecks()throws Exception{
        String second=(String)messages.contacts(ws,null,null).get(1).get("id");task("030","MAT-0003","USD",second);
        String id=template();var p=(Preview)generator.build(ws,request(id,List.of("010","020","030"),""),false);
        assertThat(p.groups()).extracting(g->g.tasks().size()).containsExactly(2,1);
        task("020","MAT-0002","EUR",party);
        assertThatThrownBy(()->generator.build(ws,request(id,List.of("010","020"),""),false)).hasMessageContaining("Currency");
        assertThatThrownBy(()->generator.build(ws,request(id,List.of(),""),false)).hasMessageContaining("Select");
    }
    @Test void wordSplitRunsAndRepeatedRows()throws Exception{
        byte[] bytes;
        try(var doc=new XWPFDocument();var out=new ByteArrayOutputStream()){
            var p=doc.createParagraph();p.createRun().setText("Ref {{nu");p.createRun().setText("mber}} done");
            doc.createTable(1,1).getRow(0).getCell(0).setText("{{item}}");doc.write(out);bytes=out.toByteArray();
        }
        assertThat(word.tokens(upload("report.docx",bytes).bytes())).containsExactly("number","item");
        var s=new DocumentSpec("報告書","","ja",false,1,"","","",List.of(field("number","number",false),field("item","taskId",true)),20,"","","",null);
        var result=word.render(bytes,s,List.of(Map.of("number","001","item","明細1"),Map.of("number","001","item","明細2")));
        try(var doc=new XWPFDocument(new ByteArrayInputStream(result))){
            assertThat(doc.getParagraphs().get(0).getText()).isEqualTo("Ref 001 done");
            assertThat(doc.getTables().get(0).getRow(1).getCell(0).getText()).isEqualTo("明細2");
        }
    }
    @Test void rejectsInvalidFilesAndLeavesNoPartialAttachments()throws Exception{
        for(String name:List.of("../memo.txt","test.xlsm","test.exe","broken.xlsx","broken.docx","bad.png"))
            assertThatThrownBy(()->upload(name,new byte[]{0,1,2}));
        assertThatThrownBy(()->upload("big.txt",new byte[DocumentFiles.LIMIT+1]));
        String draft=messages.saveDraft(ws,"",Map.of("recipientId",party,"to","contact01@example.com")).get("id").toString();
        assertThatThrownBy(()->storage.upload(ws,draft,List.of(new MockMultipartFile("files","one.txt","text/plain","x".getBytes()),new MockMultipartFile("files","two.exe","application/octet-stream",new byte[]{1}))));
        assertThat(db.history(ws)).isEmpty();assertThat(db.attachments(ws,draft)).isEmpty();
    }
    @Test void duplicateNumbersAndForeignDraftsCannotMutateSavedFiles()throws Exception{
        String template=template();var ids=List.of("010");var p=(Preview)generator.build(ws,request(template,ids,""),false);
        var confirmed=request(template,ids,p.confirmation());
        String doc=((List<?>)generator.build(ws,confirmed,true)).get(0).toString();
        assertThatThrownBy(()->generator.build(ws,confirmed,true)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(db.history(ws)).hasSize(1);
        var another=messages.contacts(ws,null,null).get(1);
        String wrong=messages.saveDraft(ws,"",Map.of("recipientId",another.get("id"),"to",another.get("email"))).get("id").toString();
        assertThatThrownBy(()->storage.attach(ws,wrong,doc)).hasMessageContaining("same registered recipient");
        String draft=storage.newDraft(ws,doc);
        assertThatThrownBy(()->messages.saveDraft(ws,draft,Map.of("recipientId",party,"to","changed@example.com"))).hasMessageContaining("Detach");
        db.delete(ws,doc);assertThat(db.download(ws,doc)).isNull();assertThat(db.attachments(ws,draft)).isEmpty();
    }
    @Test void deletedColumnsAndInvalidAmountsStopPreview()throws Exception{
        String template=template();
        task("020","MAT","","");
        tasks.save(ws,"010",new TaskWriteRequest(Map.of("qty","?","price","2","currency","USD","customer",party)));
        assertThatThrownBy(()->generator.build(ws,request(template,List.of("010"),""),false)).hasMessageContaining("numeric");
        spaces.deleteColumn(ws,"material");
        assertThatThrownBy(()->generator.build(ws,request(template,List.of("010"),""),false)).hasMessageContaining("Missing column");
        assertThat(db.history(ws)).isEmpty();
    }
    @Test void inspectRejectsUnsupportedOfficePackages()throws Exception{
        for(String entry:List.of("xl/vbaProject.bin","xl/externalLinks/externalLink1.xml","xl/large.xml")){
            try(var out=new ByteArrayOutputStream()){
                try(var zip=new java.util.zip.ZipOutputStream(out)){
                    zip.putNextEntry(new java.util.zip.ZipEntry(entry));
                    if(entry.contains("large"))zip.write(new byte[2*DocumentFiles.LIMIT+1]);else zip.write(1);
                    zip.closeEntry();
                }
                assertThatThrownBy(()->upload("template.xlsx",out.toByteArray()));
            }
        }
    }
    @Test void preservesExcelStylesAndWritesTypedValues()throws Exception{
        byte[] bytes;
        try(var book=new XSSFWorkbook();var out=new ByteArrayOutputStream()){
            var sheet=book.createSheet("Form");sheet.setColumnWidth(0,8000);
            var row=sheet.createRow(5);row.setHeightInPoints(32);var cell=row.createCell(0);var style=book.createCellStyle();
            style.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);cell.setCellStyle(style);
            sheet.createRow(8).createCell(0).setCellFormula("1+2");book.write(out);bytes=out.toByteArray();
        }
        var s=new DocumentSpec("Example","","en",false,0,"","Form","",List.of(new Binding("A6","col:qty",true,false,"number:0.00","",""),new Binding("B6","today",true,false,"date:yyyy-mm-dd","","")),10,"","","",null);
        var data=Map.of("A6","3.75","B6","2026-12-14");var output=excel.render(bytes,s,List.of(data,data));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(output))){
            var sheet=book.getSheetAt(0);assertThat(sheet.getColumnWidth(0)).isEqualTo(8000);var row=sheet.getRow(6);
            assertThat(row.getHeightInPoints()).isEqualTo(32);assertThat(row.getCell(0).getNumericCellValue()).isEqualTo(3.75);
            assertThat(row.getCell(0).getCellStyle().getBorderBottom().name()).isEqualTo("THIN");
            assertThat(row.getCell(1).getLocalDateTimeCellValue().toLocalDate()).isEqualTo(LocalDate.of(2026,12,14));
            assertThat(sheet.getRow(9).getCell(0).getCellFormula()).isEqualTo("1+2");
        }
        assertThatThrownBy(()->excel.render(bytes,new DocumentSpec("x","","en",false,0,"","Missing","",s.bindings(),2,"","","",null),List.of(data))).hasMessageContaining("sheet");
    }
    @Test void wordHeadersAndUnmappedTokens()throws Exception{
        byte[] bytes;
        try(var doc=new XWPFDocument();var out=new ByteArrayOutputStream()){
            doc.createHeader(org.apache.poi.wp.usermodel.HeaderFooterType.DEFAULT).createParagraph().createRun().setText("{{party}}");
            doc.createFooter(org.apache.poi.wp.usermodel.HeaderFooterType.DEFAULT).createParagraph().createRun().setText("{{number}}");doc.write(out);bytes=out.toByteArray();
        }
        assertThatThrownBy(()->word.render(bytes,spec(),List.of(Map.of()))).hasMessageContaining("Unmapped");
        var result=word.render(bytes,spec(),List.of(Map.of("party","架空取引先","number","123")));
        try(var doc=new XWPFDocument(new ByteArrayInputStream(result))){
            assertThat(doc.getHeaderList().get(0).getText()).contains("架空取引先");assertThat(doc.getFooterList().get(0).getText()).contains("123");
        }
    }
    @Test void starterLibraryIsEditableAndDeletedTemplatesStayDeleted()throws Exception{
        assertThat(library.library(ws)).hasSize(42);db.remove(ws,"sample-1-ja");assertThat(library.library(ws)).hasSize(41);
    }
}
