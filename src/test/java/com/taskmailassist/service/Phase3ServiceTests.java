package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.model.BulkTaskRequest;
import com.taskmailassist.model.TaskWriteRequest;
import com.taskmailassist.model.WorkspaceColumnRequest;
import com.taskmailassist.model.WorkspaceRequest;

@SpringBootTest
@ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
class Phase3ServiceTests {
	@Autowired WorkspaceService workspaces;
	@Autowired TaskService tasks;
	@Autowired WorkspaceMapper mapper;

	private WorkspaceColumnRequest column(String id, String name, String type, Object options, int position, boolean visible) {
		return new WorkspaceColumnRequest(id, name, type, options, false, position, visible);
	}

	@Test
	void columnsKeepStableIdsAndValuesAcrossRenameAndReorder() {
		String id = "phase3-columns";
		workspaces.upsert(id, new WorkspaceRequest("Trade", "trade", LocalDate.of(2026,12,10), List.of(
			column("order", "受注番号", "text", List.of(), 0, true),
			column("due", "納期", "date", List.of(), 1, true))));
		tasks.save(id, "T1", new TaskWriteRequest(Map.of("order", "SO100", "due", "2026-12-12")));
		workspaces.upsert(id, new WorkspaceRequest("Trade renamed", "trade", LocalDate.of(2026,12,10), List.of(
			column("due", "希望納期", "date", List.of(), 0, false),
			column("order", "Sales order", "text", List.of(), 1, true))));
		assertThat(mapper.findColumns(id)).extracting("id").containsExactly("due", "order");
		assertThat(mapper.findColumns(id).get(0).visible()).isFalse();
		assertThat(tasks.list(id, null).get(0).values()).containsEntry("order", "SO100");
		assertThat(tasks.list(id, null).get(0).values()).containsEntry("due", "2026-12-12");
	}

	@Test
	void validatesInputAndSupportsSortBulkUpdateAndDelete() {
		String id = "phase3-bulk";
		workspaces.upsert(id, new WorkspaceRequest("Tasks", "general", LocalDate.of(2026,12,10), List.of(
			new WorkspaceColumnRequest("title", "Title", "text", List.of(), true, 0, true),
			column("status", "Status", "select", List.of("todo", "done"), 1, true),
			column("priority", "Priority", "number", List.of(), 2, true))));
		assertThatThrownBy(() -> tasks.save(id, "bad", new TaskWriteRequest(Map.of("title", ""))))
				.hasMessageContaining("required");
		assertThatThrownBy(() -> tasks.save(id, "bad", new TaskWriteRequest(Map.of("title", "x", "priority", "wrong"))))
				.hasMessageContaining("invalid");
		tasks.save(id, "a", new TaskWriteRequest(Map.of("title", "Alpha", "priority", 2, "status", "todo")));
		tasks.save(id, "b", new TaskWriteRequest(Map.of("title", "Beta", "priority", 1, "status", "todo")));
		assertThat(tasks.list(id, null, "title", "desc")).extracting("id").containsExactly("b", "a");
		assertThat(tasks.list(id, null, "priority", "asc")).extracting("id").containsExactly("b", "a");
		assertThat(tasks.list(id, null, null, null, "status", "todo")).hasSize(2);
		assertThat(tasks.list(id, "Alpha")).extracting("id").containsExactly("a");
		tasks.bulkStatus(id, new BulkTaskRequest(List.of("a", "b"), "status", "done"));
		assertThat(tasks.list(id, null)).allSatisfy(t -> assertThat(t.values()).containsEntry("status", "done"));
		tasks.bulkDelete(id, new BulkTaskRequest(List.of("a", "b"), null, null));
		assertThat(tasks.list(id, null)).isEmpty();
	}

	@Test
	void explicitColumnAndWorkspaceDeletionStayWithinWorkspace() {
		String first = "phase3-first", second = "phase3-second";
		WorkspaceRequest request = new WorkspaceRequest("One", "general", LocalDate.of(2026,12,10),
				List.of(column("note", "Note", "text", List.of(), 0, true)));
		workspaces.upsert(first, request);
		workspaces.upsert(second, request);
		tasks.save(first, "same-id", new TaskWriteRequest(Map.of("note", "first")));
		tasks.save(second, "same-id", new TaskWriteRequest(Map.of("note", "second")));
		workspaces.deleteColumn(first, "note");
		assertThat(tasks.list(first, null).get(0).values()).doesNotContainKey("note");
		assertThat(tasks.list(second, null).get(0).values()).containsEntry("note", "second");
		workspaces.delete(first);
		assertThat(workspaces.list()).noneMatch(w -> w.id().equals(first));
		assertThat(tasks.list(second, null)).hasSize(1);
	}
}
