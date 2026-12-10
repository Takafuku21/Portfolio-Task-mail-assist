package com.taskmailassist.service;

import java.util.List;
import java.util.Map;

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

@Service
public class TaskService {
	private static final TypeReference<Map<String, Object>> VALUES_TYPE = new TypeReference<>() { };
	private final TaskMapper taskMapper;
	private final WorkspaceMapper workspaceMapper;
	private final JsonMapper objectMapper;

	public TaskService(TaskMapper taskMapper, WorkspaceMapper workspaceMapper, JsonMapper objectMapper) {
		this.taskMapper = taskMapper;
		this.workspaceMapper = workspaceMapper;
		this.objectMapper = objectMapper;
	}

	public List<TaskResponse> list(String workspaceId, String search) {
		requireWorkspace(workspaceId);
		return taskMapper.findAll(workspaceId).stream()
				.filter(task -> search == null || search.isBlank()
						|| task.getId().toLowerCase().contains(search.toLowerCase())
						|| task.getSearchableText().toLowerCase().contains(search.toLowerCase()))
				.map(task -> new TaskResponse(task.getId(), fromJson(task.getValuesJson())))
				.toList();
	}

	@Transactional
	public TaskResponse save(String workspaceId, String taskId, TaskWriteRequest request) {
		requireWorkspace(workspaceId);
		if (taskId == null || taskId.isBlank() || taskId.length() > 128
				|| request == null || request.values() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "タスクIDとタスク値が必要です。");
		}
		TaskRecord record = toRecord(taskId, request.values());
		if (taskMapper.count(workspaceId, taskId) == 0) {
			taskMapper.insert(workspaceId, record);
		} else {
			taskMapper.update(workspaceId, record);
		}
		return new TaskResponse(taskId, request.values());
	}

	@Transactional
	public void delete(String workspaceId, String taskId) {
		requireWorkspace(workspaceId);
		taskMapper.delete(workspaceId, taskId);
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
