package com.taskmailassist.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.taskmailassist.mapper.ImportMapper;
import com.taskmailassist.mapper.TaskMapper;
import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.model.ImportOptions;
import com.taskmailassist.model.ImportMappingProfile;
import com.taskmailassist.model.TaskRecord;
import com.taskmailassist.model.WorkspaceColumn;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Server-side CSV/XLSX parsing, validation, import planning, and export. */
@Service
public class SpreadsheetService {
    private static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final int MAX_ROWS = 10_000;
    private static final int MAX_COLUMNS = 200;
    private static final TypeReference<Map<String, Object>> VALUES = new TypeReference<>() { };
    private final WorkspaceMapper workspaceMapper;
    private final TaskMapper taskMapper;
    private final ImportMapper importMapper;
    private final TaskService taskService;
    private final JsonMapper json;
    private final WorkspaceAccessService access;

    public SpreadsheetService(WorkspaceMapper workspaceMapper, TaskMapper taskMapper, ImportMapper importMapper,
            TaskService taskService, JsonMapper json, WorkspaceAccessService access) {
        this.workspaceMapper = workspaceMapper;
        this.taskMapper = taskMapper;
        this.importMapper = importMapper;
        this.taskService = taskService;
        this.json = json;
        this.access=access;
    }

    public Map<String, Object> inspect(String workspaceId, String fileName, byte[] bytes, int headerRow, int sheetIndex) {
        requireWorkspace(workspaceId); validateUpload(fileName, bytes);
        SheetData data = read(fileName, bytes, headerRow, sheetIndex);
        List<Map<String, Object>> preview = data.rows().stream().limit(20).map(r -> rowView(data.headers(), r)).toList();
        List<Map<String, Object>> sheets = new ArrayList<>();
        if (isXlsx(fileName)) {
            try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
                for (int i = 0; i < book.getNumberOfSheets(); i++) sheets.add(Map.of("index", i, "name", book.getSheetName(i)));
            } catch (IOException e) { throw badFile(); }
        } else sheets.add(Map.of("index", 0, "name", "CSV"));
        return Map.of("fileName", fileName, "sheets", sheets, "headers", data.headers(), "rows", preview,
                "rowCount", data.rows().size(), "headerRow", headerRow);
    }

    public Map<String, Object> preview(String workspaceId, String fileName, byte[] bytes, ImportOptions options) {
        return plan(workspaceId, fileName, bytes, options);
    }

    @Transactional
    public Map<String, Object> execute(String workspaceId, String fileName, byte[] bytes, ImportOptions options) {
        access.requireWrite(workspaceId);
        Map<String, Object> plan = plan(workspaceId, fileName, bytes, options);
        @SuppressWarnings("unchecked") List<Map<String, Object>> errors = (List<Map<String, Object>>) plan.get("errors");
        if (!errors.isEmpty() && !options.continueOnError())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import contains errors; no data was changed. Review the preview or explicitly enable valid-row import.");
        @SuppressWarnings("unchecked") List<Map<String, Object>> changes = (List<Map<String, Object>>) plan.get("changes");
        int inserted = 0, updated = 0, unchanged = 0, skipped = 0;
        for (Map<String, Object> change : changes) {
            String action = (String) change.get("action");
            if (action.equals("skip")) { skipped++; continue; }
            @SuppressWarnings("unchecked") Map<String, Object> values = (Map<String, Object>) change.get("values");
            String id = (String) change.get("taskId");
            TaskRecord task = toRecord(id, values);
            if (action.equals("insert")) { taskMapper.insert(workspaceId, task); inserted++; }
            else if (action.equals("update")) { taskMapper.update(workspaceId, task); updated++; }
            else unchanged++;
        }
        importMapper.insertHistory(UUID.randomUUID().toString(), workspaceId, safeFileName(fileName), options.mode(),
                inserted, updated, unchanged, skipped, errors.size(), errors.isEmpty() ? "SUCCESS" : "PARTIAL");
        return Map.of("inserted", inserted, "updated", updated, "unchanged", unchanged,
                "skipped", skipped, "errors", errors.size(), "result", errors.isEmpty() ? "SUCCESS" : "PARTIAL");
    }

    private Map<String, Object> plan(String workspaceId, String fileName, byte[] bytes, ImportOptions options) {
        requireWorkspace(workspaceId); validateUpload(fileName, bytes);
        if (options == null || options.headerRow() < 1 || options.headerRow() > 100 || options.mapping() == null
                || !Set.of("append", "update", "upsert").contains(options.mode())) throw badRequest("Invalid import options");
        SheetData sheet = read(fileName, bytes, options.headerRow(), options.sheetIndex());
        List<WorkspaceColumn> columns = workspaceMapper.findColumns(workspaceId);
        Map<String, WorkspaceColumn> byId = new LinkedHashMap<>(); columns.forEach(c -> byId.put(c.id(), c));
        Map<String, String> mapping = options.mapping();
        for (var e : mapping.entrySet()) if (!e.getValue().isBlank() && !byId.containsKey(e.getValue())) throw badRequest("Unknown target column ID");
        Set<String> targetIds = new HashSet<>();
        for (String id : mapping.values()) if (id != null && !id.isBlank() && !targetIds.add(id)) throw badRequest("A target column can only be mapped once");
        List<String> keys = options.keyColumnIds() == null ? List.of() : options.keyColumnIds();
        if (!options.mode().equals("append") && (keys.isEmpty() || keys.stream().anyMatch(id -> !byId.containsKey(id))))
            throw badRequest("Choose one or more valid matching key columns");

        List<TaskRecord> existing = taskMapper.findAll(workspaceId);
        int nextTaskNumber = existing.stream().map(TaskRecord::getId)
                .filter(id -> id.matches("T[0-9]{3,}"))
                .mapToInt(id -> Integer.parseInt(id.substring(1))).max().orElse(0) + 1;
        Map<String, List<TaskRecord>> existingByKey = new HashMap<>();
        if (!keys.isEmpty()) for (TaskRecord t : existing) {
            Map<String, Object> vals = json.readValue(t.getValuesJson(), VALUES);
            String k = key(vals, keys, byId); if (k != null) existingByKey.computeIfAbsent(k, ignored -> new ArrayList<>()).add(t);
        }
        List<Map<String, Object>> errors = new ArrayList<>(), changes = new ArrayList<>();
        Set<String> seenIncoming = new HashSet<>(); int skipped = 0, unchanged = 0, inserts = 0, updates = 0;
        for (int i = 0; i < sheet.rows().size(); i++) {
            List<String> raw = sheet.rows().get(i); int rowNum = sheet.sourceRows().get(i);
            if (raw.stream().allMatch(String::isBlank)) { skipped++; continue; }
            int rowErrorsBefore = errors.size();
            Map<String, Object> incoming = new LinkedHashMap<>();
            for (var entry : mapping.entrySet()) {
                String colId = entry.getValue(); if (colId == null || colId.isBlank()) continue;
                int source; try { source = Integer.parseInt(entry.getKey()); } catch (NumberFormatException ex) { continue; }
                if (source >= 0 && source < raw.size()) {
                    String value = raw.get(source).trim();
                    if (!value.isEmpty() || options.overwriteBlank()) incoming.put(colId, convert(value, byId.get(colId), rowNum, errors));
                }
            }
            if (errors.size() > rowErrorsBefore) { skipped++; changes.add(change("skip", null, incoming, Map.of())); continue; }
            if (incoming.isEmpty()) { skipped++; continue; }
            String incomingKey = keys.isEmpty() ? null : key(incoming, keys, byId);
            if (!keys.isEmpty() && incomingKey == null) {
                errors.add(error(rowNum, keys.toString(), "", "照合キーが空欄です")); skipped++; changes.add(change("skip", null, incoming, Map.of())); continue;
            }
            if (incomingKey != null && !seenIncoming.add(incomingKey)) {
                errors.add(error(rowNum, keys.toString(), incomingKey, "ファイル内に重複する照合キーがあります")); skipped++; changes.add(change("skip", null, incoming, Map.of())); continue;
            }
            List<TaskRecord> matches = incomingKey == null ? List.of() : existingByKey.getOrDefault(incomingKey, List.of());
            if (matches.size() > 1) {
                errors.add(error(rowNum, keys.toString(), incomingKey, "既存データに同じ照合キーが複数あります")); skipped++; changes.add(change("skip", null, incoming, Map.of())); continue;
            }
            if (matches.isEmpty()) {
                if (options.mode().equals("update")) { skipped++; changes.add(change("skip", null, incoming, Map.of())); }
                else {
                    try { taskService.validateImportValues(workspaceId, incoming); }
                    catch (RuntimeException ex) { errors.add(validationError(rowNum, incoming, byId, ex)); skipped++; changes.add(change("skip", null, incoming, Map.of())); continue; }
                    inserts++; changes.add(change("insert", taskId(nextTaskNumber++), incoming, Map.of()));
                }
                continue;
            }
            if (options.mode().equals("append")) { inserts++; changes.add(change("insert", taskId(nextTaskNumber++), incoming, Map.of())); continue; }
            TaskRecord current = matches.get(0); Map<String, Object> before = json.readValue(current.getValuesJson(), VALUES);
            Map<String, Object> after = new LinkedHashMap<>(before); after.putAll(incoming);
            try { taskService.validateImportValues(workspaceId, after); }
            catch (RuntimeException ex) { errors.add(validationError(rowNum, after, byId, ex)); skipped++; changes.add(change("skip", null, after, before)); continue; }
            if (sameValues(before, after, byId)) { unchanged++; changes.add(change("unchanged", current.getId(), before, before)); }
            else { updates++; changes.add(change("update", current.getId(), after, before)); }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fileName", safeFileName(fileName)); result.put("workspaceId", workspaceId); result.put("rowCount", sheet.rows().size());
        result.put("insertCount", inserts); result.put("updateCount", updates); result.put("unchangedCount", unchanged);
        result.put("duplicateCount", errors.stream().filter(e -> String.valueOf(e.get("reason")).contains("重複")).count());
        result.put("errorCount", errors.size()); result.put("skipCount", skipped); result.put("errors", errors); result.put("changes", changes);
        return result;
    }

    private Object convert(String text, WorkspaceColumn column, int row, List<Map<String, Object>> errors) {
        if (text.isEmpty()) return "";
        try {
            return switch (column.type()) {
                case "number" -> Double.valueOf(text.replace(",", ""));
                case "date" -> parseDate(text);
                case "datetime" -> parseDateTime(text);
                case "check" -> Set.of("true", "yes", "1", "はい", "✓").contains(text.toLowerCase(Locale.ROOT));
                case "multiselect" -> java.util.Arrays.stream(text.split("[,;]", -1)).map(String::trim).filter(v -> !v.isEmpty()).toList();
                default -> text;
            };
        } catch (RuntimeException ex) {
            errors.add(error(row, column.name(), text, "データ型に合わない値です")); return text;
        }
    }

    private String parseDate(String text) {
        for (DateTimeFormatter f : List.of(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("M/d/uuuu"),
                DateTimeFormatter.ofPattern("M/d/uu"), DateTimeFormatter.ofPattern("M-d-uuuu"), DateTimeFormatter.ofPattern("M-d-uu"),
                DateTimeFormatter.ofPattern("MM/dd/uuuu"), DateTimeFormatter.ofPattern("uuuu/M/d"),
                DateTimeFormatter.ofPattern("uuuu年M月d日"))) {
            try { return LocalDate.parse(text, f).toString(); } catch (DateTimeParseException ignored) { }
        }
        throw new IllegalArgumentException("Invalid date");
    }

    private String parseDateTime(String text) {
        String normalized=text.trim().replace(' ', 'T');
        try { return java.time.LocalDateTime.parse(normalized).toString(); } catch (DateTimeParseException ignored) { }
        for (java.time.format.DateTimeFormatter f : List.of(DateTimeFormatter.ofPattern("uuuu/M/d H:mm"),
                DateTimeFormatter.ofPattern("uuuu/M/d H:mm:ss"), DateTimeFormatter.ofPattern("M/d/uuuu H:mm"),
                DateTimeFormatter.ofPattern("M/d/uuuu H:mm:ss"), DateTimeFormatter.ofPattern("M/d/uu H:mm"),
                DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm"), DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss"))) {
            try { return java.time.LocalDateTime.parse(text, f).toString(); } catch (DateTimeParseException ignored) { }
        }
        throw new IllegalArgumentException("Invalid datetime");
    }

    private SheetData read(String fileName, byte[] bytes, int headerRow, int sheetIndex) {
        if (headerRow < 1 || headerRow > 100) throw badRequest("Header row must be 1-100");
        if (isXlsx(fileName)) {
            try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
                if (sheetIndex < 0 || sheetIndex >= book.getNumberOfSheets()) throw badRequest("Unknown worksheet");
                Sheet sheet = book.getSheetAt(sheetIndex); DataFormatter formatter = new DataFormatter(Locale.ROOT);
                Row header = sheet.getRow(headerRow - 1); if (header == null) throw badRequest("Header row is empty");
                if (header.getLastCellNum() > MAX_COLUMNS) throw badRequest("File exceeds 200 columns");
                int count = Math.max(0, header.getLastCellNum()); if (count == 0) throw badRequest("No columns found");
                List<String> headers = new ArrayList<>(); for (int c = 0; c < count; c++) headers.add(cell(header, c, formatter));
                List<List<String>> rows = new ArrayList<>(); List<Integer> sourceRows = new ArrayList<>();
                for (int r = headerRow; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r); List<String> values = new ArrayList<>();
                    for (int c = 0; c < count; c++) values.add(row == null ? "" : cell(row, c, formatter));
                    rows.add(values); sourceRows.add(r + 1); if (rows.size() > MAX_ROWS) throw badRequest("File exceeds 10,000 data rows");
                }
                return new SheetData(headers, rows, sourceRows);
            } catch (ResponseStatusException e) { throw e; } catch (Exception e) { throw badFile(); }
        }
        try {
            String text = decodeCsv(bytes);
            try (Reader reader = new java.io.StringReader(text); CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {
                List<List<String>> all = new ArrayList<>(); for (CSVRecord row : parser) {
                    if (row.size() > MAX_COLUMNS) throw badRequest("File exceeds 200 columns");
                    List<String> r = new ArrayList<>(); row.forEach(r::add); all.add(r);
                    if (all.size() > MAX_ROWS + headerRow) throw badRequest("File exceeds 10,000 data rows");
                }
                if (all.size() < headerRow) throw badRequest("Header row is missing");
                List<String> headers = all.get(headerRow - 1); if (headers.size() > MAX_COLUMNS) throw badRequest("File exceeds 200 columns");
                List<List<String>> rows = all.subList(headerRow, all.size()); List<Integer> sourceRows = new ArrayList<>();
                for (int i = 0; i < rows.size(); i++) sourceRows.add(headerRow + i + 1);
                return new SheetData(headers, rows, sourceRows);
            }
        } catch (ResponseStatusException e) { throw e; } catch (Exception e) { throw badFile(); }
    }

    private String decodeCsv(byte[] bytes) throws CharacterCodingException {
        int offset = bytes.length >= 3 && (bytes[0] & 255) == 0xEF && (bytes[1] & 255) == 0xBB && (bytes[2] & 255) == 0xBF ? 3 : 0;
        try { return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset)).toString(); }
        catch (CharacterCodingException ex) { return java.nio.charset.Charset.forName("windows-31j").decode(ByteBuffer.wrap(bytes)).toString(); }
    }

    private Map<String, Object> rowView(List<String> headers, List<String> row) {
        Map<String, Object> view = new LinkedHashMap<>(); for (int i = 0; i < headers.size(); i++) view.put(headers.get(i), i < row.size() ? row.get(i) : ""); return view;
    }
    private String cell(Row row, int col, DataFormatter formatter) { Cell cell = row.getCell(col); return cell == null ? "" : formatter.formatCellValue(cell); }
    private String key(Map<String, Object> values, List<String> ids, Map<String, WorkspaceColumn> columns) {
        List<String> parts = new ArrayList<>(); for (String id : ids) {
            Object v = values.get(id); if (v == null || String.valueOf(v).isBlank()) return null;
            String normalized=String.valueOf(v).trim().toLowerCase(Locale.ROOT);
            if ("number".equals(columns.get(id).type())) {
                try { normalized=new java.math.BigDecimal(normalized.replace(",", "")).stripTrailingZeros().toPlainString(); }
                catch (NumberFormatException ignored) { }
            }
            parts.add(normalized);
        }
        return Base64.getEncoder().encodeToString(String.join("\u001f", parts).getBytes(StandardCharsets.UTF_8));
    }
    private boolean sameValues(Map<String,Object> before, Map<String,Object> after, Map<String,WorkspaceColumn> columns) {
        if (!before.keySet().equals(after.keySet())) return false;
        for (String id : before.keySet()) {
            Object left=before.get(id),right=after.get(id);
            if (left instanceof Number && right instanceof Number && columns.containsKey(id) && "number".equals(columns.get(id).type())) {
                if (new java.math.BigDecimal(String.valueOf(left)).compareTo(new java.math.BigDecimal(String.valueOf(right))) != 0) return false;
            } else if (!java.util.Objects.equals(left,right)) return false;
        }
        return true;
    }
    private Map<String, Object> error(int row, String column, String value, String reason) { return Map.of("row", row, "column", column, "value", value, "reason", reason); }
    private String rootMessage(RuntimeException e) { return e.getMessage() == null ? "Invalid value" : e.getMessage(); }
    private Map<String, Object> validationError(int row, Map<String,Object> values, Map<String,WorkspaceColumn> columns, RuntimeException exception) {
        String reason=rootMessage(exception);
        WorkspaceColumn column=columns.values().stream().filter(c->reason.contains(c.name())).findFirst().orElse(null);
        return error(row,column==null?"":column.name(),column==null?"":String.valueOf(values.getOrDefault(column.id(),"")),reason);
    }
    private Map<String, Object> change(String action, String taskId, Map<String, Object> values, Map<String, Object> before) {
        Map<String, Object> item = new LinkedHashMap<>(); item.put("action", action); item.put("taskId", taskId); item.put("values", values); item.put("before", before); return item;
    }
    private TaskRecord toRecord(String id, Map<String, Object> values) {
        TaskRecord t = new TaskRecord(); t.setId(id); t.setValuesJson(json.writeValueAsString(values));
        t.setSearchableText(values.values().stream().filter(v -> v != null).map(String::valueOf).reduce("", (a,b) -> a + " " + b).toLowerCase(Locale.ROOT)); return t;
    }
    private void validateUpload(String name, byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty or exceeds 10 MB");
        if (name == null || !(name.toLowerCase(Locale.ROOT).endsWith(".csv") || name.toLowerCase(Locale.ROOT).endsWith(".xlsx"))) throw badFile();
        if (name.toLowerCase(Locale.ROOT).endsWith(".csv") && bytes.length > 3 && bytes[0] == 'P' && bytes[1] == 'K') throw badFile();
    }
    private boolean isXlsx(String fileName) { return fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx"); }
    private ResponseStatusException badFile() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported, mismatched, or damaged CSV/XLSX file"); }
    private ResponseStatusException badRequest(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }
    private String safeFileName(String name) { return name == null ? "upload" : java.nio.file.Path.of(name).getFileName().toString().substring(0, Math.min(255, java.nio.file.Path.of(name).getFileName().toString().length())); }
    private String taskId(int number) { return "T" + String.format(Locale.ROOT, "%03d", number); }
    private void requireWorkspace(String id) { access.requireRead(id); if (workspaceMapper.findById(id) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Workspace not found"); }

    public List<ImportMappingProfile> profiles(String workspaceId) { requireWorkspace(workspaceId); return importMapper.profiles(workspaceId); }
    @Transactional public ImportMappingProfile saveProfile(String workspaceId, String id, String name, String headers, String mapping) {
        access.requireWrite(workspaceId);
        requireWorkspace(workspaceId); if (name == null || name.isBlank() || name.length() > 200) throw badRequest("Profile name is required");
        String profileId = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        if (id == null || id.isBlank()) importMapper.insertProfile(profileId, workspaceId, name.trim(), headers, mapping);
        else if (importMapper.updateProfile(profileId, workspaceId, name.trim(), headers, mapping) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return new ImportMappingProfile(profileId, name.trim(), headers, mapping);
    }
    @Transactional public void deleteProfile(String workspaceId, String id) { access.requireWrite(workspaceId); requireWorkspace(workspaceId); if (importMapper.deleteProfile(workspaceId, id) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
    public List<com.taskmailassist.model.ImportHistory> histories(String workspaceId) { requireWorkspace(workspaceId); return importMapper.histories(workspaceId); }

    public byte[] export(String workspaceId, List<String> ids, boolean visibleOnly, boolean csv) {
        requireWorkspace(workspaceId); List<WorkspaceColumn> columns = workspaceMapper.findColumns(workspaceId).stream().filter(c -> !visibleOnly || c.visible()).toList();
        List<TaskRecord> tasks = taskMapper.findAll(workspaceId).stream().filter(t -> ids == null || ids.isEmpty() || ids.contains(t.getId())).toList();
        if (csv) {
            StringBuilder out = new StringBuilder(); out.append(quoteCsv("管理ID")).append(columns.stream().map(c -> quoteCsv(c.name())).reduce((a,b)->a+","+b).orElse("")).append("\r\n");
            for (TaskRecord t : tasks) { Map<String,Object> vals=json.readValue(t.getValuesJson(),VALUES); out.append(quoteCsv(t.getId())).append(",").append(columns.stream().map(c -> quoteCsv(csvSafe(String.valueOf(vals.getOrDefault(c.id(), ""))))).reduce((a,b)->a+","+b).orElse("")).append("\r\n"); }
            return ("\uFEFF" + out).getBytes(StandardCharsets.UTF_8);
        }
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet=book.createSheet("Tasks"); var header=sheet.createRow(0); Font bold=book.createFont();bold.setBold(true); CellStyle hs=book.createCellStyle();hs.setFont(bold);
            CellStyle dateStyle=book.createCellStyle();dateStyle.setDataFormat(book.getCreationHelper().createDataFormat().getFormat("yyyy-mm-dd"));
            CellStyle dateTimeStyle=book.createCellStyle();dateTimeStyle.setDataFormat(book.getCreationHelper().createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            var idHeader=header.createCell(0);idHeader.setCellValue("管理ID");idHeader.setCellStyle(hs);
            for(int c=0;c<columns.size();c++){var cell=header.createCell(c+1);cell.setCellValue(columns.get(c).name());cell.setCellStyle(hs);}
            for(int r=0;r<tasks.size();r++){Map<String,Object> vals=json.readValue(tasks.get(r).getValuesJson(),VALUES);var row=sheet.createRow(r+1);row.createCell(0).setCellValue(tasks.get(r).getId());for(int c=0;c<columns.size();c++){
                WorkspaceColumn definition=columns.get(c);Object value=vals.get(definition.id());Cell cell=row.createCell(c+1);
                if(value==null){cell.setCellValue("");continue;}
                if(definition.type().equals("number")&&value instanceof Number n){cell.setCellValue(n.doubleValue());continue;}
                if(definition.type().equals("date")){try{cell.setCellValue(java.sql.Date.valueOf(LocalDate.parse(String.valueOf(value))));cell.setCellStyle(dateStyle);continue;}catch(RuntimeException ignored){}}
                if(definition.type().equals("datetime")){try{java.time.LocalDateTime dateTime=java.time.LocalDateTime.parse(String.valueOf(value));cell.setCellValue(java.util.Date.from(dateTime.atZone(java.time.ZoneId.systemDefault()).toInstant()));cell.setCellStyle(dateTimeStyle);continue;}catch(RuntimeException ignored){}}
                cell.setCellValue(csvSafe(String.valueOf(value)));
            }}
            sheet.createFreezePane(0,1); if(!columns.isEmpty())sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0,Math.max(0,tasks.size()),0,columns.size()-1));
            for(int c=0;c<columns.size();c++)sheet.autoSizeColumn(c);book.write(out);return out.toByteArray();
        } catch(IOException e){throw new IllegalStateException(e);}
    }

    public byte[] template(String workspaceId, boolean withSample) {
        requireWorkspace(workspaceId); List<WorkspaceColumn> columns=workspaceMapper.findColumns(workspaceId);
        try(XSSFWorkbook book=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            var sheet=book.createSheet("Tasks");var header=sheet.createRow(0);CreationHelper helper=book.getCreationHelper();
            CellStyle dateStyle=book.createCellStyle();dateStyle.setDataFormat(helper.createDataFormat().getFormat("yyyy-mm-dd"));
            CellStyle dateTimeStyle=book.createCellStyle();dateTimeStyle.setDataFormat(helper.createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            CellStyle numberStyle=book.createCellStyle();numberStyle.setDataFormat(helper.createDataFormat().getFormat("#,##0.###"));
            for(int c=0;c<columns.size();c++){WorkspaceColumn col=columns.get(c);header.createCell(c).setCellValue(col.name()+(col.required()?" *":""));
                if(col.type().equals("date")||col.type().equals("datetime")||col.type().equals("number")){CellStyle style=col.type().equals("date")?dateStyle:col.type().equals("datetime")?dateTimeStyle:numberStyle;for(int r=1;r<=500;r++){var row=sheet.getRow(r);if(row==null)row=sheet.createRow(r);row.createCell(c).setCellStyle(style);}}
                if(List.of("select","multiselect").contains(col.type())){List<String> opts=json.readValue(col.optionsJson(),new TypeReference<List<String>>(){});if(!opts.isEmpty()&&opts.size()<50){DataValidationHelper vh=sheet.getDataValidationHelper();DataValidationConstraint constraint=vh.createExplicitListConstraint(opts.toArray(String[]::new));DataValidation validation=vh.createValidation(constraint,new CellRangeAddressList(1,500,c,c));sheet.addValidationData(validation);}}
                sheet.setColumnWidth(c,Math.min(12000,Math.max(3500,col.name().length()*550)));
            }
            if(withSample&&!columns.isEmpty()){
                var row=sheet.getRow(1);if(row==null)row=sheet.createRow(1);
                for(int c=0;c<columns.size();c++){WorkspaceColumn col=columns.get(c);Cell cell=row.getCell(c);if(cell==null)cell=row.createCell(c);
                    List<String> options=List.of();if(List.of("select","multiselect").contains(col.type()))options=json.readValue(col.optionsJson(),new TypeReference<List<String>>(){});
                    switch(col.type()){
                        case "number" -> cell.setCellValue(1);
                        case "date" -> {cell.setCellValue(java.sql.Date.valueOf("2026-12-10"));cell.setCellStyle(dateStyle);}
                        case "datetime" -> {cell.setCellValue(java.util.Date.from(java.time.LocalDateTime.parse("2026-12-10T09:00:00").atZone(java.time.ZoneId.systemDefault()).toInstant()));cell.setCellStyle(dateTimeStyle);}
                        case "check" -> cell.setCellValue(true);
                        case "select" -> cell.setCellValue(options.isEmpty()?"":options.get(0));
                        case "multiselect" -> cell.setCellValue(options.isEmpty()?"":options.get(0));
                        case "email" -> cell.setCellValue("demo@example.test");
                        case "url" -> cell.setCellValue("https://example.test");
                        default -> cell.setCellValue("サンプル");
                    }
                }
            }
            sheet.createFreezePane(0,1);book.write(out);return out.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private String csvSafe(String v) { String x=v==null?"":v; return x.matches("^[\\s]*[=+@].*") || x.matches("^[\\s]*-[^0-9].*") ? "'"+x : x; }
    private String quoteCsv(String value){return "\""+value.replace("\"","\"\"")+"\"";}
    private record SheetData(List<String> headers,List<List<String>> rows,List<Integer> sourceRows){}
}
