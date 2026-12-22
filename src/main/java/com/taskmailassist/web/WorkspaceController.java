package com.taskmailassist.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.taskmailassist.model.MigrationRequest;
import com.taskmailassist.model.TaskResponse;
import com.taskmailassist.model.TaskWriteRequest;
import com.taskmailassist.model.BulkTaskRequest;
import com.taskmailassist.model.WorkspaceRecord;
import com.taskmailassist.model.WorkspaceRequest;
import com.taskmailassist.service.TaskService;
import com.taskmailassist.service.WorkspaceService;

@RestController
@RequestMapping("/api/workspaces")
public class WorkspaceController {
	private final WorkspaceService workspaceService;
	private final TaskService taskService;

	public WorkspaceController(WorkspaceService workspaceService, TaskService taskService) {
		this.workspaceService = workspaceService;
		this.taskService = taskService;
	}

	@GetMapping
	public List<WorkspaceRecord> listWorkspaces() {
		return workspaceService.list();
	}

	@DeleteMapping("/{workspaceId}")
	public ResponseEntity<Void> deleteWorkspace(@PathVariable String workspaceId) {
		workspaceService.delete(workspaceId);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{workspaceId}/columns/{columnId}")
	public ResponseEntity<Void> deleteColumn(@PathVariable String workspaceId, @PathVariable String columnId) {
		workspaceService.deleteColumn(workspaceId, columnId);
		return ResponseEntity.noContent().build();
	}

	@PutMapping("/{workspaceId}")
	public ResponseEntity<Void> saveWorkspace(@PathVariable String workspaceId,
			@RequestBody WorkspaceRequest request) {
		workspaceService.upsert(workspaceId, request);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/import")
	public ResponseEntity<Void> importLegacyData(@RequestBody MigrationRequest request) {
		workspaceService.importLegacy(request);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{workspaceId}/columns")
	public com.taskmailassist.model.WorkspaceColumn addColumn(@PathVariable String workspaceId,
			@RequestBody com.taskmailassist.model.WorkspaceColumnRequest request) {
		return workspaceService.addColumn(workspaceId, request);
	}

	@GetMapping("/{workspaceId}/tasks")
	public List<TaskResponse> listTasks(@PathVariable String workspaceId,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String sortColumn,
			@RequestParam(required = false) String direction,
			@RequestParam(required = false) String filterColumn,
			@RequestParam(required = false) String filterValue) {
		return taskService.list(workspaceId, search, sortColumn, direction, filterColumn, filterValue);
	}

	@GetMapping("/{workspaceId}/columns")
	public List<com.taskmailassist.model.WorkspaceColumn> listColumns(@PathVariable String workspaceId) {
		return workspaceService.columns(workspaceId);
	}

	@GetMapping("/{workspaceId}/tasks/{taskId}")
	public TaskResponse taskDetail(@PathVariable String workspaceId, @PathVariable String taskId) {
		return taskService.detail(workspaceId, taskId);
	}

	@PostMapping("/{workspaceId}/tasks/bulk-delete")
	public ResponseEntity<Void> bulkDelete(@PathVariable String workspaceId, @RequestBody BulkTaskRequest request) {
		taskService.bulkDelete(workspaceId, request);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{workspaceId}/tasks/bulk-status")
	public ResponseEntity<Void> bulkStatus(@PathVariable String workspaceId, @RequestBody BulkTaskRequest request) {
		taskService.bulkStatus(workspaceId, request);
		return ResponseEntity.noContent().build();
	}

	@PutMapping("/{workspaceId}/tasks/{taskId}")
	public TaskResponse saveTask(@PathVariable String workspaceId, @PathVariable String taskId,
			@RequestBody TaskWriteRequest request) {
		return taskService.save(workspaceId, taskId, request);
	}

	@DeleteMapping("/{workspaceId}/tasks/{taskId}")
	public ResponseEntity<Void> deleteTask(@PathVariable String workspaceId, @PathVariable String taskId) {
		taskService.delete(workspaceId, taskId);
		return ResponseEntity.noContent().build();
	}
}
