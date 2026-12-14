package com.taskmailassist.service;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.stereotype.Service;
import com.taskmailassist.model.DocumentSpec;
import static com.taskmailassist.service.DocumentFiles.invalid;

@Service
public class ExcelDocumentService {
    public List<String> sheets(byte[] file)throws IOException{
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(file))){List<String> names=new ArrayList<>();book.forEach(sheet->names.add(sheet.getSheetName()));return names;}
    }
    public byte[] render(byte[] file,DocumentSpec spec,List<Map<String,String>> lines)throws IOException {
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(file));var out=new ByteArrayOutputStream()){
            var sheet=book.getSheet(spec.sheet());if(sheet!=null&&book.getSheetVisibility(book.getSheetIndex(sheet))!=SheetVisibility.VISIBLE)throw invalid("Target sheet must be visible");
            if(sheet==null)throw invalid("Unknown sheet");
            int base=-1,extra=lines.size()-1;
            Set<String> targets=new HashSet<>();
            for(var mapping:spec.bindings()){
                String address=mapping.target().toUpperCase(Locale.ROOT);
                if(!address.matches("[A-Z]{1,3}[1-9][0-9]{0,6}")||!targets.add(address))throw invalid("Invalid or duplicate Excel cell");
                var ref=new CellReference(address);
                if(ref.getRow()>100000||ref.getCol()<0||ref.getCol()>16383)throw invalid("Cell out of bounds");
                if(mapping.detail()){if(base>=0&&base!=ref.getRow())throw invalid("Use one detail prototype row");base=ref.getRow();}
            }
            if(base>=0&&extra>0){
                for(var merge:sheet.getMergedRegions())if(merge.getFirstRow()<=base&&merge.getLastRow()>=base)throw invalid("Merged detail rows cannot expand");
                if(sheet.getNumMergedRegions()>0||!sheet.getTables().isEmpty())throw invalid("Use a plain unmerged detail area for row expansion");
                var original=sheet.getRow(base);
                if(original!=null)for(var cell:original)if(cell.getCellType()==CellType.FORMULA)throw invalid("Detail-row formula cannot be copied safely");
                if(sheet.getLastRowNum()>base){
                    if(book.getPrintArea(book.getSheetIndex(sheet))!=null||sheet.getDrawingPatriarch()!=null||!sheet.getTables().isEmpty())throw invalid("Expansion intersects a structured sheet or print layout");
                    sheet.shiftRows(base+1,sheet.getLastRowNum(),extra,true,false);
                }
                for(int i=1;i<=extra;i++){var next=sheet.createRow(base+i);if(original!=null){next.setHeight(original.getHeight());for(var cell:original){var copy=next.createCell(cell.getColumnIndex());copy.copyCellFrom(cell,new CellCopyPolicy());}}}
            }
            for(var b:spec.bindings()){
                var ref=new CellReference(b.target().toUpperCase(Locale.ROOT));
                for(int i=0;i<(b.detail()?lines.size():1);i++){
                    int index=ref.getRow()+(b.detail()?i:base>=0&&ref.getRow()>base?extra:0);
                    var row=sheet.getRow(index);if(row==null)row=sheet.createRow(index);
                    var cell=row.getCell(ref.getCol(),Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
                    if(cell.getCellType()==CellType.FORMULA)throw invalid("Mapping would overwrite a formula");
                    String value=lines.get(i).get(b.target());
                    if(b.source().endsWith(".imageData")&&!value.isBlank()){
                        var logo=DocumentLogo.read(value);
                        int picture=book.addPicture(logo.bytes(),logo.type().ooxmlId);
                        var anchor=book.getCreationHelper().createClientAnchor();
                        anchor.setCol1(ref.getCol());anchor.setCol2(ref.getCol()+1);anchor.setRow1(index);anchor.setRow2(index+1);
                        sheet.createDrawingPatriarch().createPicture(anchor,picture);cell.setBlank();continue;
                    }
                    String format=Objects.toString(b.format(),"");
                    if(!value.isEmpty()&&format.startsWith("number:")){cell.setCellValue(new BigDecimal(value).doubleValue());style(book,cell,format.substring(7));}
                    else if(!value.isEmpty()&&format.startsWith("date:")){cell.setCellValue(LocalDate.parse(value));style(book,cell,format.substring(5));}
                    else cell.setCellValue(value);
                }
            }
            book.write(out);return out.toByteArray();
        }
    }
    private void style(XSSFWorkbook book,XSSFCell cell,String pattern){
        var style=book.createCellStyle();style.cloneStyleFrom(cell.getCellStyle());style.setDataFormat(book.createDataFormat().getFormat(pattern));cell.setCellStyle(style);
    }
}
