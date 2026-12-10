package com.taskmailassist.web;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.taskmailassist.model.ImportOptions;
import com.taskmailassist.model.ImportMappingProfile;
import com.taskmailassist.service.SpreadsheetService;

import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/imports")
public class ImportController {
    private final SpreadsheetService spreadsheets;
    private final JsonMapper json;
    public ImportController(SpreadsheetService spreadsheets, JsonMapper json) { this.spreadsheets = spreadsheets; this.json = json; }

    @PostMapping("/inspect")
    public Map<String,Object> inspect(@PathVariable String workspaceId, @RequestParam MultipartFile file,
            @RequestParam(defaultValue="1") int headerRow, @RequestParam(defaultValue="0") int sheetIndex) throws Exception {
        return spreadsheets.inspect(workspaceId, file.getOriginalFilename(), file.getBytes(), headerRow, sheetIndex);
    }
    @PostMapping("/preview")
    public Map<String,Object> preview(@PathVariable String workspaceId, @RequestParam MultipartFile file,
            @RequestParam String options) throws Exception {
        return spreadsheets.preview(workspaceId, file.getOriginalFilename(), file.getBytes(), json.readValue(options, ImportOptions.class));
    }
    @PostMapping("/execute")
    public Map<String,Object> execute(@PathVariable String workspaceId, @RequestParam MultipartFile file,
            @RequestParam String options) throws Exception {
        return spreadsheets.execute(workspaceId, file.getOriginalFilename(), file.getBytes(), json.readValue(options, ImportOptions.class));
    }
    @GetMapping("/profiles") public List<ImportMappingProfile> profiles(@PathVariable String workspaceId){return spreadsheets.profiles(workspaceId);}
    @PostMapping("/profiles") public ImportMappingProfile saveProfile(@PathVariable String workspaceId,@RequestBody Map<String,String> body){
        return spreadsheets.saveProfile(workspaceId,body.get("id"),body.get("name"),body.getOrDefault("headers","[]"),body.getOrDefault("mapping","{}"));
    }
    @DeleteMapping("/profiles/{id}") public ResponseEntity<Void> deleteProfile(@PathVariable String workspaceId,@PathVariable String id){spreadsheets.deleteProfile(workspaceId,id);return ResponseEntity.noContent().build();}
    @GetMapping("/history") public List<com.taskmailassist.model.ImportHistory> history(@PathVariable String workspaceId){return spreadsheets.histories(workspaceId);}
    @GetMapping("/export") public ResponseEntity<byte[]> export(@PathVariable String workspaceId,
            @RequestParam(defaultValue="csv") String format,@RequestParam(required=false) List<String> ids,
            @RequestParam(defaultValue="false") boolean allColumns){
        boolean csv=!format.equalsIgnoreCase("xlsx");byte[] bytes=spreadsheets.export(workspaceId,ids,!allColumns,csv);
        String name="taskmail-"+workspaceId+(csv?".csv":".xlsx");
        return download(bytes,name,csv?"text/csv;charset=UTF-8":"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }
    @GetMapping("/template") public ResponseEntity<byte[]> template(@PathVariable String workspaceId,
            @RequestParam(defaultValue="false") boolean sample){return download(spreadsheets.template(workspaceId,sample),"taskmail-template-"+workspaceId+".xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");}
    private ResponseEntity<byte[]> download(byte[] bytes,String name,String type){
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type)).header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(name,StandardCharsets.UTF_8).build().toString()).body(bytes);
    }
}
