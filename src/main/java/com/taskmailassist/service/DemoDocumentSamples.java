package com.taskmailassist.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.core.io.ClassPathResource;

import com.taskmailassist.model.DocumentSpec;
import com.taskmailassist.model.DocumentSpec.Binding;

/** Demo mappings built on the packaged Office samples. */
final class DemoDocumentSamples {
    private DemoDocumentSamples() {}

    record Sample(String id, DocumentSpec spec, String format, byte[] content) {}
    private record Field(String key, String source, String ja, String en) {
        String label(String lang) { return "ja".equals(lang) ? ja : en; }
    }

    private static final List<Field> HEADER = List.of(
        new Field("number","number","書類番号","Number"),
        new Field("party","party:recipient.companyName","宛先会社","Company"),
        new Field("contact","party:recipient.contactName","担当者","Contact"),
        new Field("date","today","作成日","Date"));

    static List<Sample> create(String lang) throws IOException {
        boolean ja="ja".equals(lang);
        return List.of(
            sample("order-report",11,ja?"受注残・納期状況報告書":"Order Backlog and Delivery Report","customerContact",lang),
            sample("purchase-order",2,ja?"発注書":"Purchase Order","supplierContact",lang),
            sample("warehouse-instruction",15,ja?"倉庫作業指示書":"Warehouse Work Instruction","warehouseContact",lang));
    }

    private static Sample sample(String id,int original,String title,String recipient,String lang) throws IOException {
        var details=new ArrayList<>(List.of(
            new Field("order","col:orderNo","受注番号","Order"),
            new Field("line","col:lineNo","明細番号","Line"),
            new Field("code","col:productCode","商品コード","Product code"),
            new Field("item","col:product","商品名","Product"),
            new Field("quantity",original==2?"col:quantity":"col:remaining",
                original==2?"発注数量":"残数量",original==2?"Order qty":"Remaining qty"),
            new Field("due",original==15?"col:confirmedDate":"col:dueDate",
                original==15?"確定納期":"希望納期",original==15?"Confirmed date":"Requested date")));
        if(original==11) {
            details.add(new Field("confirmed","col:confirmedDate","確定納期","Confirmed date"));
            details.add(new Field("status","col:status","状況","Status"));
        }
        boolean word=original==15;
        String format=word?"docx":"xlsx";
        String name=title+" / SAMPLE";
        var bindings=new ArrayList<Binding>();
        var resource=new ClassPathResource("portfolio-documents/"+original+"-"+lang+"."+format);
        try(var input=resource.getInputStream();var output=new ByteArrayOutputStream()) {
            if(word) {
                try(var doc=new XWPFDocument(input)) {
                    doc.getParagraphs().get(0).getRuns().get(0).setText(name,0);
                    doc.getParagraphs().get(1).getRuns().get(0).setText("",0);
                    doc.getParagraphs().get(2).getRuns().get(0).setText("",0);
                    for(var field:HEADER) {
                        doc.createParagraph().createRun().setText(field.label(lang)+": {{"+field.key()+"}}");
                        bindings.add(binding(field.key(),field,false));
                    }
                    doc.removeBodyElement(doc.getPosOfTable(doc.getTables().get(0)));
                    var table=doc.createTable(2,details.size());
                    for(int i=0;i<details.size();i++) {
                        var field=details.get(i);
                        table.getRow(0).getCell(i).setText(field.label(lang));
                        table.getRow(1).getCell(i).setText("{{"+field.key()+"}}");
                        bindings.add(binding(field.key(),field,true));
                    }
                    doc.write(output);
                }
            } else {
                try(var book=new XSSFWorkbook(input)) {
                    var sheet=book.getSheet("Form");
                    sheet.getRow(0).getCell(0).setCellValue(name);
                    for(int i=0;i<HEADER.size();i++) {
                        var field=HEADER.get(i);
                        var row=sheet.getRow(i+1);
                        if(row==null) row=sheet.createRow(i+1);
                        row.getCell(0,org.apache.poi.ss.usermodel.Row.MissingCellPolicy.CREATE_NULL_AS_BLANK).setCellValue(field.label(lang));
                        bindings.add(binding("B"+(i+2),field,false));
                    }
                    sheet.getRow(4).removeCell(sheet.getRow(4).getCell(1));
                    sheet.removeRow(sheet.getRow(6));
                    var columns=sheet.createRow(5);
                    for(int i=0;i<details.size();i++) {
                        var field=details.get(i);
                        columns.createCell(i).setCellValue(field.label(lang));
                        sheet.setColumnWidth(i,(i==3?28:17)*256);
                        bindings.add(binding(Character.toString('A'+i)+"7",field,true));
                    }
                    book.write(output);
                }
            }
            var spec=new DocumentSpec(name,"",lang,true,original,"SAMPLE / 架空の書類。正式使用前に確認してください。",
                "Form","{{type}}_{{number}}",bindings,100,"orderNo",recipient,recipient,null);
            return new Sample("demo-"+id+"-"+lang,spec,format,output.toByteArray());
        }
    }

    private static Binding binding(String target,Field field,boolean detail) {
        return new Binding(target,field.source(),detail,false,"","","");
    }
}
