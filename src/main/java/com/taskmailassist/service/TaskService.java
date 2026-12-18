package com.taskmailassist.service;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import com.taskmailassist.mapper.TaskMapper;
import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.model.TaskRecord;
import com.taskmailassist.model.TaskResponse;
import com.taskmailassist.model.TaskWriteRequest;
import com.taskmailassist.model.WorkspaceColumn;
import com.taskmailassist.model.BulkTaskRequest;

@Service
public class TaskService {
	private static final TypeReference<Map<String, Object>> VALUES_TYPE = new TypeReference<>() { };
	private final TaskMapper taskMapper;
	private final WorkspaceMapper workspaceMapper;
	private final JsonMapper objectMapper;
	private final WorkspaceAccessService access;

	public TaskService(TaskMapper taskMapper, WorkspaceMapper workspaceMapper, JsonMapper objectMapper, WorkspaceAccessService access) {
		this.taskMapper = taskMapper;
		this.workspaceMapper = workspaceMapper;
		this.objectMapper = objectMapper;
		this.access = access;
	}

	public List<TaskResponse> list(String workspaceId, String search) {
		access.requireRead(workspaceId);
		return list(workspaceId, search, null, null);
	}

	public TaskResponse detail(String workspaceId, String taskId) {
		access.requireRead(workspaceId);
		requireWorkspace(workspaceId);
		TaskRecord task = taskMapper.findById(workspaceId, taskId);
		if (task == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found");
		return new TaskResponse(task.getId(), fromJson(task.getValuesJson()));
	}

	public List<TaskResponse> list(String workspaceId, String search, String sortColumn, String direction) {
		access.requireRead(workspaceId);
		return list(workspaceId, search, sortColumn, direction, null, null);
	}

	public List<TaskResponse> list(String workspaceId, String search, String sortColumn, String direction,
			String filterColumn, String filterValue) {
		access.requireRead(workspaceId);
		requireWorkspace(workspaceId);
		List<WorkspaceColumn> columns = workspaceMapper.findColumns(workspaceId);
		if (filterColumn != null && columns.stream().noneMatch(c -> c.id().equals(filterColumn)))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown filter column");
		List<TaskResponse> results = new ArrayList<>(taskMapper.findAll(workspaceId).stream()
				.filter(task -> search == null || search.isBlank()
						|| task.getId().toLowerCase().contains(search.toLowerCase())
						|| task.getSearchableText().toLowerCase().contains(search.toLowerCase()))
				.map(task -> new TaskResponse(task.getId(), fromJson(task.getValuesJson())))
				.filter(task -> filterColumn == null || filterValue == null ||
						(filterValue.equals(String.valueOf(task.values().get(filterColumn))) ||
						 task.values().get(filterColumn) instanceof List<?> list && list.contains(filterValue)))
				.toList());
		WorkspaceColumn sort = columns.stream().filter(c -> c.id().equals(sortColumn)).findFirst().orElse(null);
		if (sort != null) {
			Comparator<TaskResponse> comparator = sort.type().equals("number") ?
					Comparator.comparingDouble(t -> t.values().get(sortColumn) instanceof Number n ? n.doubleValue() : Double.NEGATIVE_INFINITY) :
					Comparator.comparing(t -> String.valueOf(t.values().getOrDefault(sortColumn, "")), String.CASE_INSENSITIVE_ORDER);
			if ("desc".equalsIgnoreCase(direction)) comparator = comparator.reversed();
			results.sort(comparator.thenComparing(TaskResponse::id));
		}
		return results;
	}

	@Transactional
	public TaskResponse save(String workspaceId, String taskId, TaskWriteRequest request) {
		access.requireWrite(workspaceId);
		requireWorkspace(workspaceId);
		if (taskId == null || taskId.isBlank() || taskId.length() > 128
				|| request == null || request.values() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "タスクIDとタスク値が必要です。");
		}
		TaskRecord record = toRecord(taskId, request.values());
		validate(workspaceId, request.values());
		if (taskMapper.count(workspaceId, taskId) == 0) {
			taskMapper.insert(workspaceId, record);
		} else {
			taskMapper.update(workspaceId, record);
		}
		return new TaskResponse(taskId, request.values());
	}

	@Transactional
	public void delete(String workspaceId, String taskId) {
		access.requireWrite(workspaceId);
		requireWorkspace(workspaceId);
		taskMapper.delete(workspaceId, taskId);
	}

	@Transactional
	public void bulkDelete(String workspaceId, BulkTaskRequest request) {
		access.requireWrite(workspaceId);
		requireWorkspace(workspaceId);
		if (request == null || request.ids() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		request.ids().forEach(id -> taskMapper.delete(workspaceId, id));
	}

	@Transactional
	public void bulkStatus(String workspaceId, BulkTaskRequest request) {
		access.requireWrite(workspaceId);
		requireWorkspace(workspaceId);
		if (request == null || request.ids() == null || request.statusColumnId() == null)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		WorkspaceColumn column = workspaceMapper.findColumns(workspaceId).stream()
				.filter(c -> c.id().equals(request.statusColumnId()) && c.type().equals("select"))
				.findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
		if (!options(column).contains(request.status())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		for (TaskRecord record : taskMapper.findAll(workspaceId)) {
			if (request.ids().contains(record.getId())) {
				Map<String, Object> values = fromJson(record.getValuesJson());
				values.put(column.id(), request.status());
				validate(workspaceId, values);
				taskMapper.update(workspaceId, toRecord(record.getId(), values));
			}
		}
	}

	void removeColumnValues(String workspaceId, String columnId) {
		access.requireWrite(workspaceId);
		for (TaskRecord record : taskMapper.findAll(workspaceId)) {
			Map<String, Object> values = fromJson(record.getValuesJson());
			if (values.remove(columnId) != null)
				taskMapper.update(workspaceId, toRecord(record.getId(), values));
		}
	}

	boolean hasValue(String workspaceId, String columnId) {
		return taskMapper.findAll(workspaceId).stream().map(t -> fromJson(t.getValuesJson()).get(columnId))
				.anyMatch(v -> v != null && !v.equals("") && !(v instanceof List<?> list && list.isEmpty()));
	}

	boolean allHaveValue(String workspaceId, String columnId) {
		return taskMapper.findAll(workspaceId).stream().map(t -> fromJson(t.getValuesJson()).get(columnId))
				.allMatch(v -> v != null && !v.equals("") && !(v instanceof List<?> list && list.isEmpty()));
	}

	boolean optionsCompatible(String workspaceId, String columnId, List<?> options) {
		return taskMapper.findAll(workspaceId).stream().map(t -> fromJson(t.getValuesJson()).get(columnId))
				.allMatch(v -> v == null || v.equals("") || v instanceof List<?> list && options.containsAll(list) || options.contains(v));
	}

	private void validate(String workspaceId, Map<String, Object> values) {
		for (WorkspaceColumn column : workspaceMapper.findColumns(workspaceId)) {
			Object value = values.get(column.id());
			boolean empty = value == null || value instanceof String s && s.isBlank()
					|| value instanceof List<?> list && list.isEmpty();
			if (column.required() && empty) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, column.name() + " is required");
			if (empty) continue;
			try {
				switch (column.type()) {
					case "number" -> { if (!(value instanceof Number n) || !Double.isFinite(n.doubleValue())) throw new IllegalArgumentException(); }
					case "date" -> LocalDate.parse(String.valueOf(value));
					case "datetime" -> LocalDateTime.parse(String.valueOf(value));
					case "select" -> { if (!options(column).contains(value)) throw new IllegalArgumentException(); }
					case "multiselect" -> { if (!(value instanceof List<?> list) || !options(column).containsAll(list)) throw new IllegalArgumentException(); }
					case "check" -> { if (!(value instanceof Boolean)) throw new IllegalArgumentException(); }
					case "email" -> { if (!String.valueOf(value).matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new IllegalArgumentException(); }
					case "url" -> { URI uri = URI.create(String.valueOf(value)); if (!List.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null) throw new IllegalArgumentException(); }
					default -> { if (!(value instanceof String)) throw new IllegalArgumentException(); }
				}
			} catch (RuntimeException exception) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, column.name() + " has an invalid value");
			}
		}
	}

	public void validateImportValues(String workspaceId, Map<String, Object> values) {
		access.requireWrite(workspaceId);
		validate(workspaceId, values);
	}

	private List<String> options(WorkspaceColumn column) {
		return objectMapper.readValue(column.optionsJson(), new TypeReference<List<String>>() { });
	}

	TaskRecord toRecord(String id, Map<String, Object> values) {
		String json = objectMapper.writeValueAsString(values);
		String searchable = values.values().stream().filter(value -> value != null)
				.map(String::valueOf).reduce("", (left, right) -> left + " " + right).toLowerCase();
		TaskRecord task = new TaskRecord();
		task.setId(id);
		task.setValuesJson(json);
		task.setSearchableText(searchable);
		return task;
	}

	private Map<String, Object> fromJson(String json) {
		return objectMapper.readValue(json, VALUES_TYPE);
	}

	private void requireWorkspace(String id) {
		if (id == null || workspaceMapper.findById(id) == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ワークスペースが見つかりません。");
		}
	}
}
