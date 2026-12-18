package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.mapper.TaskMapper;
import com.taskmailassist.model.ImportOptions;
import com.taskmailassist.model.TaskWriteRequest;
import com.taskmailassist.model.WorkspaceColumnRequest;
import com.taskmailassist.model.WorkspaceRequest;

@SpringBootTest
@ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
class SpreadsheetServiceTests {
    private static final String WS = "phase4-import-test";
    @Autowired SpreadsheetService spreadsheets;
    @Autowired WorkspaceService workspaces;
    @Autowired TaskService tasks;
    @Autowired WorkspaceMapper workspaceMapper;
    @Autowired TaskMapper taskMapper;

    @BeforeEach
    void setup() {
        taskMapper.findAll(WS).forEach(task -> taskMapper.delete(WS, task.getId()));
        workspaces.upsert(WS, new WorkspaceRequest("Phase 4 Test", "general", LocalDate.of(2026, 12, 10), List.of(
                new WorkspaceColumnRequest("order", "受注番号", "text", List.of(), true, 0, true),
                new WorkspaceColumnRequest("line", "明細番号", "text", List.of(), true, 1, true),
                new WorkspaceColumnRequest("due", "納期", "date", List.of(), false, 2, true),
                new WorkspaceColumnRequest("memo", "メモ", "text", List.of(), false, 3, true),
                new WorkspaceColumnRequest("open", "残数量", "number", List.of(), false, 4, true))));
    }

    @Test
    void utf8BomCsvUpsertUsesCompositeKeysAndKeepsUnmappedMemo() {
        tasks.save(WS, "existing", new TaskWriteRequest(Map.of("order", "001000", "line", "10", "due", "2026-12-15", "memo", "手入力メモ")));
        String csv = "\uFEFFSales Document,Item,Confirmed Delivery Date,Customer\r\n"
                + "001000,10,2026/12/20,株式会社サンプル\r\n"
                + "001000,20,2026/12/22,架空商事\r\n";
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        Map<String,String> map = new LinkedHashMap<>(); map.put("0", "order"); map.put("1", "line"); map.put("2", "due");
        ImportOptions options = new ImportOptions(1, 0, map, "upsert", List.of("order", "line"), false, false);
        Map<String,Object> preview = spreadsheets.preview(WS, "orders.csv", bytes, options);
        assertThat(preview).containsEntry("insertCount", 1).containsEntry("updateCount", 1).containsEntry("errorCount", 0);
        Map<String,Object> result = spreadsheets.execute(WS, "orders.csv", bytes, options);
        assertThat(result).containsEntry("inserted", 1).containsEntry("updated", 1).containsEntry("errors", 0);
        var saved = tasks.list(WS, null);
        assertThat(saved).hasSize(2);
        assertThat(saved).anySatisfy(t -> assertThat(t.values()).containsEntry("order", "001000")
                .containsEntry("line", "10").containsEntry("due", "2026-12-20").containsEntry("memo", "手入力メモ"));
        assertThat(saved).anySatisfy(t -> assertThat(t.values()).containsEntry("line", "20").containsEntry("due", "2026-12-22"));
    }

    @Test
    void duplicateIncomingCompositeKeyIsReportedAndAtomicByDefault() {
        String csv = "Sales Document,Item,Confirmed Delivery Date\n001000,10,2026-12-20\n001000,10,2026-12-21\n";
        ImportOptions options = new ImportOptions(1, 0, Map.of("0", "order", "1", "line", "2", "due"),
                "upsert", List.of("order", "line"), false, false);
        Map<String,Object> preview = spreadsheets.preview(WS, "dup.csv", csv.getBytes(StandardCharsets.UTF_8), options);
        assertThat(preview).containsEntry("errorCount", 1).containsEntry("insertCount", 1);
        assertThatThrownBy(() -> spreadsheets.execute(WS, "dup.csv", csv.getBytes(StandardCharsets.UTF_8), options))
                .hasMessageContaining("contains errors");
        assertThat(tasks.list(WS, null)).isEmpty();
    }

    @Test
    void mappingProfilesAndExcelTemplateAreWorkspaceScoped() {
        var profile = spreadsheets.saveProfile(WS, null, "SAP export", "[\"Sales Document\"]", "{\"0\":\"order\"}");
        assertThat(spreadsheets.profiles(WS)).extracting("id").contains(profile.id());
        assertThat(spreadsheets.template(WS, false)).startsWith(new byte[]{'P','K'});
        tasks.save(WS,"export-test",new TaskWriteRequest(Map.of("order","001234","line","010","due","2026-12-20","memo","=1+1","open",12)));
        byte[] csv=spreadsheets.export(WS, null, false, true);
        assertThat(csv).startsWith(new byte[]{(byte)0xEF,(byte)0xBB,(byte)0xBF});
        assertThat(new String(csv,StandardCharsets.UTF_8)).contains("'=1+1");
        byte[] xlsx=spreadsheets.export(WS,null,false,false);
        try(org.apache.poi.ss.usermodel.Workbook book=org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(xlsx))){
            var sheet=book.getSheetAt(0);
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("001234");
            assertThat(sheet.getRow(1).getCell(2).getCellType()).isEqualTo(org.apache.poi.ss.usermodel.CellType.NUMERIC);
            assertThat(sheet.getRow(1).getCell(3).getStringCellValue()).isEqualTo("'=1+1");
        }catch(java.io.IOException e){throw new AssertionError(e);}
        spreadsheets.deleteProfile(WS, profile.id());
        assertThat(spreadsheets.profiles(WS)).isEmpty();
    }

    @Test
    void generatedSapWorkbookIsReadableAndPreservesFormattedIdentifiers() throws Exception {
        byte[] xlsx = java.nio.file.Files.readAllBytes(java.nio.file.Path.of("SAP_Sales_Order_sample.xlsx"));
        Map<String,Object> inspected = spreadsheets.inspect(WS, "SAP_Sales_Order_sample.xlsx", xlsx, 1, 0);
        assertThat(inspected).containsEntry("rowCount", 20);
        @SuppressWarnings("unchecked") List<Map<String,Object>> rows=(List<Map<String,Object>>) inspected.get("rows");
        assertThat(rows.get(0)).containsEntry("Sales Document", "0041001").containsEntry("Item", "010");
    }

    @Test
    void sampleAndUpdateWorkbooksImportWithoutDeletingOmittedRows() throws Exception {
        Map<String,String> map=Map.of("0","order","1","line","7","open","9","due");
        ImportOptions append=new ImportOptions(1,0,map,"append",List.of(),false,false);
        byte[] sample=java.nio.file.Files.readAllBytes(java.nio.file.Path.of("SAP_Sales_Order_sample.xlsx"));
        assertThat(spreadsheets.execute(WS,"SAP_Sales_Order_sample.xlsx",sample,append)).containsEntry("inserted",20);
        byte[] update=java.nio.file.Files.readAllBytes(java.nio.file.Path.of("SAP_Sales_Order_update.xlsx"));
        ImportOptions upsert=new ImportOptions(1,0,map,"upsert",List.of("order","line"),false,false);
        assertThat(spreadsheets.preview(WS,"SAP_Sales_Order_update.xlsx",update,upsert))
                .containsEntry("insertCount",2).containsEntry("updateCount",2).containsEntry("unchangedCount",1);
        assertThat(spreadsheets.execute(WS,"SAP_Sales_Order_update.xlsx",update,upsert))
                .containsEntry("inserted",2).containsEntry("updated",2).containsEntry("unchanged",1);
        assertThat(tasks.list(WS,null)).hasSize(22);
        assertThat(spreadsheets.histories(WS).stream().filter(h->h.fileName().startsWith("SAP_Sales_Order_")).count()).isEqualTo(2);
    }

    @Test
    void windows31jInputAndRowLevelValidationSupportSafePartialImport() {
        String csv="受注番号,明細番号,納期,メモ\r\n001234,010,2026-12-20,架空取引先\r\n001235,010,2026-13-40,不正日付\r\n";
        byte[] bytes=csv.getBytes(java.nio.charset.Charset.forName("windows-31j"));
        ImportOptions atomic=new ImportOptions(1,0,Map.of("0","order","1","line","2","due","3","memo"),"append",List.of(),false,false);
        Map<String,Object> preview=spreadsheets.preview(WS,"orders.csv",bytes,atomic);
        assertThat(preview).containsEntry("insertCount",1).containsEntry("errorCount",1);
        assertThatThrownBy(()->spreadsheets.execute(WS,"orders.csv",bytes,atomic)).hasMessageContaining("contains errors");
        assertThat(tasks.list(WS,null)).isEmpty();
        ImportOptions partial=new ImportOptions(1,0,atomic.mapping(),"append",List.of(),false,true);
        assertThat(spreadsheets.execute(WS,"orders.csv",bytes,partial)).containsEntry("inserted",1).containsEntry("errors",1).containsEntry("result","PARTIAL");
        assertThat(tasks.list(WS,null)).singleElement().satisfies(t->assertThat(t.values()).containsEntry("memo","架空取引先"));
    }

    @Test
    void invalidDateXlsxIsReportedBeforeImport() throws Exception {
        byte[] bytes=java.nio.file.Files.readAllBytes(java.nio.file.Path.of("SAP_Sales_Order_error_invalid_date.xlsx"));
        ImportOptions options=new ImportOptions(1,0,Map.of("0","order","1","line","8","due"),"append",List.of(),false,false);
        Map<String,Object> preview=spreadsheets.preview(WS,"SAP_Sales_Order_error_invalid_date.xlsx",bytes,options);
        assertThat(preview).containsEntry("insertCount",0).containsEntry("errorCount",1);
        assertThat(tasks.list(WS,null)).isEmpty();
    }
}
