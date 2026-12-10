package com.taskmailassist.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;
import com.taskmailassist.mapper.TaskMapper;
import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.model.LegacyTaskRequest;
import com.taskmailassist.model.LegacyWorkspaceRequest;
import com.taskmailassist.model.MigrationRequest;
import com.taskmailassist.model.TaskRecord;
import com.taskmailassist.model.WorkspaceColumn;
import com.taskmailassist.model.WorkspaceColumnRequest;
import com.taskmailassist.model.WorkspaceRecord;
import com.taskmailassist.model.WorkspaceRequest;

@Service
public class WorkspaceService {
	private final WorkspaceMapper workspaceMapper;
	private final TaskMapper taskMapper;
	private final TaskService taskService;
	private final JsonMapper objectMapper;

	public WorkspaceService(WorkspaceMapper workspaceMapper, TaskMapper taskMapper,
			TaskService taskService, JsonMapper objectMapper) {
		this.workspaceMapper = workspaceMapper;
		this.taskMapper = taskMapper;
		this.taskService = taskService;
		this.objectMapper = objectMapper;
	}

	public List<WorkspaceRecord> list() {
		return workspaceMapper.findAll();
	}

	@Transactional
	public void upsert(String id, WorkspaceRequest request) {
		WorkspaceRecord workspace = workspace(id, request.name(), request.kind(), request.referenceDate());
		if (workspaceMapper.findById(id) == null) {
			workspaceMapper.insert(workspace);
		} else {
			workspaceMapper.update(workspace);
		}
		replaceColumns(id, request.columns());
	}

	@Transactional
	public void importLegacy(MigrationRequest request) {
		if (request == null || request.workspaces() == null) {
			return;
		}
		for (LegacyWorkspaceRequest legacy : request.workspaces()) {
			WorkspaceRecord workspace = workspace(legacy.id(), legacy.name(), legacy.kind(), legacy.referenceDate());
			if (workspaceMapper.findById(workspace.id()) == null) {
				workspaceMapper.insert(workspace);
			} else {
				workspaceMapper.update(workspace);
			}
			replaceColumns(workspace.id(), legacy.columns());
			if (legacy.tasks() != null) {
				for (LegacyTaskRequest task : legacy.tasks()) {
					if (task != null && task.id() != null && task.values() != null
							&& taskMapper.count(workspace.id(), task.id()) == 0) {
						taskMapper.insert(workspace.id(), taskService.toRecord(task.id(), task.values()));
					}
				}
			}
		}
	}

	private void replaceColumns(String workspaceId, List<WorkspaceColumnRequest> requests) {
		workspaceMapper.deleteColumns(workspaceId);
		if (requests == null) {
			return;
		}
		List<WorkspaceColumn> columns = new ArrayList<>();
		for (int i = 0; i < requests.size(); i++) {
			WorkspaceColumnRequest request = requests.get(i);
			if (request == null || blank(request.id()) || blank(request.name()) || blank(request.type())) {
				continue;
			}
			columns.add(new WorkspaceColumn(request.id(), request.name(), request.type(), toJson(request.options()),
					Boolean.TRUE.equals(request.required()), request.position() == null ? i : request.position()));
		}
		for (WorkspaceColumn column : columns) {
			workspaceMapper.insertColumn(workspaceId, column);
		}
	}

	private WorkspaceRecord workspace(String id, String name, String kind, LocalDate referenceDate) {
		if (blank(id) || id.length() > 64 || blank(name) || name.length() > 200) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ワークスペースIDと200文字以内の名前が必要です。");
		}
		return new WorkspaceRecord(id, name.trim(), blank(kind) ? "blank" : kind,
				referenceDate == null ? LocalDate.now() : referenceDate);
	}

	private String toJson(Object value) {
		if (value == null) {
			return "[]";
		}
		return objectMapper.writeValueAsString(value);
	}

	private boolean blank(String value) {
		return value == null || value.isBlank();
	}
}
