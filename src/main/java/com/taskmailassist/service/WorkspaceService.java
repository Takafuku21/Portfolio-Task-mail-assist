package com.taskmailassist.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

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
	private final WorkspaceAccessService access;

	public WorkspaceService(WorkspaceMapper workspaceMapper, TaskMapper taskMapper,
			TaskService taskService, JsonMapper objectMapper, WorkspaceAccessService access) {
		this.workspaceMapper = workspaceMapper;
		this.taskMapper = taskMapper;
		this.taskService = taskService;
		this.objectMapper = objectMapper;
		this.access = access;
	}

	public List<WorkspaceRecord> list() {
		String userId=access.currentUserId();
		return access.isAdmin()?workspaceMapper.findAll():workspaceMapper.findOwned(userId);
	}

	public List<WorkspaceColumn> columns(String workspaceId) {
		access.requireRead(workspaceId);
		if (workspaceMapper.findById(workspaceId) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		return workspaceMapper.findColumns(workspaceId);
	}

	@Transactional
	public WorkspaceColumn addColumn(String workspaceId, WorkspaceColumnRequest request) {
		access.requireWrite(workspaceId);
		WorkspaceRecord workspace = workspaceMapper.findById(workspaceId);
		if (workspace == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		List<WorkspaceColumn> existing = workspaceMapper.findColumns(workspaceId);
		if (request == null || request.id() == null || request.id().isBlank() || request.id().length() > 100
				|| request.name() == null || request.name().isBlank() || request.name().length() > 200
				|| existing.stream().anyMatch(c -> c.id().equals(request.id()) || c.name().equalsIgnoreCase(request.name())))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Column ID and unique name are required");
		WorkspaceColumn column = new WorkspaceColumn(request.id(), request.name().trim(), request.type() == null ? "text" : request.type(),
				toJson(request.options()), Boolean.TRUE.equals(request.required()), request.position() == null ? existing.size() : request.position(),
				!Boolean.FALSE.equals(request.visible()));
		if (!Set.of("text", "long", "number", "date", "datetime", "select", "multiselect", "check", "email", "url", "contact").contains(column.type()))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid column type");
		if (column.position() < 0 || column.position() > existing.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid column position");
		if (Set.of("select", "multiselect").contains(column.type())) {
			List<?> options = request.options() instanceof List<?> list ? list : List.of();
			if (options.isEmpty() || options.stream().anyMatch(option -> !(option instanceof String value) || value.isBlank())
					|| new HashSet<>(options).size() != options.size())
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid column options");
		}
		workspaceMapper.insertColumn(workspaceId, column);
		return column;
	}

	@Transactional
	public void delete(String id) {
		access.requireWrite(id);
		if (workspaceMapper.findById(id) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		workspaceMapper.deleteWorkspace(id);
	}

	@Transactional
	public void deleteColumn(String workspaceId, String columnId) {
		access.requireWrite(workspaceId);
		if (workspaceMapper.findById(workspaceId) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		if (workspaceMapper.findColumns(workspaceId).stream().noneMatch(c -> c.id().equals(columnId)))
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		taskService.removeColumnValues(workspaceId, columnId);
		workspaceMapper.deleteColumn(workspaceId, columnId);
	}

	@Transactional
	public void upsert(String id, WorkspaceRequest request) {
		WorkspaceRecord workspace = workspace(id, request.name(), request.kind(), request.referenceDate());
		if (workspaceMapper.findById(id) == null) {
			workspaceMapper.insert(workspace, access.requireCreateWorkspace());
		} else {
			access.requireWrite(id);
			workspaceMapper.update(workspace);
		}
		replaceColumns(id, request.columns());
	}

	@Transactional
	public void importLegacy(MigrationRequest request) {
		String owner=access.requireCreateWorkspace();
		if (request == null || request.workspaces() == null) {
			return;
		}
		for (LegacyWorkspaceRequest legacy : request.workspaces()) {
			WorkspaceRecord workspace = workspace(legacy.id(), legacy.name(), legacy.kind(), legacy.referenceDate());
			if (workspaceMapper.findById(workspace.id()) == null) {
				workspaceMapper.insert(workspace, owner);
			} else {
				access.requireWrite(workspace.id());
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
		if (requests == null) {
			return;
		}
		List<WorkspaceColumn> columns = new ArrayList<>();
		List<WorkspaceColumn> existing = workspaceMapper.findColumns(workspaceId);
		Set<String> ids = new HashSet<>(), names = new HashSet<>();
		for (int i = 0; i < requests.size(); i++) {
			WorkspaceColumnRequest request = requests.get(i);
			if (request == null || blank(request.id()) || blank(request.name()) || blank(request.type())
					|| request.id().length() > 100 || request.name().length() > 200
					|| !ids.add(request.id()) || !names.add(request.name())
					|| !Set.of("text", "long", "number", "date", "datetime", "select", "multiselect", "check", "email", "url", "contact").contains(request.type()))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid column definition");
			WorkspaceColumn previous = existing.stream()
					.filter(c -> c.id().equals(request.id())).findFirst().orElse(null);
			if (previous != null && !previous.type().equals(request.type()) && taskService.hasValue(workspaceId, request.id()))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Column type is in use");
			if (Boolean.TRUE.equals(request.required()) && !taskService.allHaveValue(workspaceId, request.id()))
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Required column has empty tasks");
			if (List.of("select", "multiselect").contains(request.type())) {
				if (!(request.options() instanceof List<?> options) || options.isEmpty() ||
						options.stream().anyMatch(option -> !(option instanceof String text) || text.isBlank()) ||
						new HashSet<>(options).size() != options.size() ||
						!taskService.optionsCompatible(workspaceId, request.id(), options))
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Column options are invalid");
			}
			columns.add(new WorkspaceColumn(request.id(), request.name(), request.type(), toJson(request.options()),
					Boolean.TRUE.equals(request.required()), request.position() == null ? i : request.position(),
					!Boolean.FALSE.equals(request.visible())));
		}
		for (WorkspaceColumn column : columns) {
			if (existing.stream().anyMatch(c -> c.id().equals(column.id())))
				workspaceMapper.updateColumn(workspaceId, column);
			else workspaceMapper.insertColumn(workspaceId, column);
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
