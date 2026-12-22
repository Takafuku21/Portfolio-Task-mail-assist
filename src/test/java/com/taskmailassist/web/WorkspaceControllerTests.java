package com.taskmailassist.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
@org.springframework.context.annotation.Import(LegacyAuthenticatedMockMvcConfig.class)
class WorkspaceControllerTests {
	@Autowired
	private MockMvc mockMvc;

	@Test
	void tasksCanBeCreatedEditedSearchedAndDeletedWithinAWorkspace() throws Exception {
		mockMvc.perform(put("/api/workspaces/ws-test").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"テスト用ワークスペース","kind":"trade","referenceDate":"2026-12-10",
						 "columns":[{"id":"task","name":"タスク名","type":"text","options":[],"position":0}]}
						"""))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/workspaces/ws-test/columns"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value("task"));

		mockMvc.perform(put("/api/workspaces/ws-test/tasks/T-001").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"values\":{\"task\":\"納期を確認\",\"due\":\"2026-12-20\"}}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.values.task").value("納期を確認"));

		mockMvc.perform(get("/api/workspaces/ws-test/tasks").param("search", "納期"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value("T-001"));
		mockMvc.perform(get("/api/workspaces/ws-test/tasks/T-001"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.values.task").value("納期を確認"));

		mockMvc.perform(put("/api/workspaces/ws-test/tasks/T-001").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"values\":{\"task\":\"納期回答済み\"}}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.values.task").value("納期回答済み"));

		mockMvc.perform(delete("/api/workspaces/ws-test/tasks/T-001").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/workspaces/ws-test/tasks"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
		mockMvc.perform(get("/api/workspaces/ws-test/tasks/T-001"))
				.andExpect(status().isNotFound());
	}

	@Test
	void tasksAreIsolatedByWorkspace() throws Exception {
		mockMvc.perform(put("/api/workspaces/ws-one").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"One\",\"kind\":\"trade\",\"referenceDate\":\"2026-12-10\",\"columns\":[]}"))
				.andExpect(status().isNoContent());
		mockMvc.perform(put("/api/workspaces/ws-two").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Two\",\"kind\":\"general\",\"referenceDate\":\"2026-12-10\",\"columns\":[]}"))
				.andExpect(status().isNoContent());
		mockMvc.perform(put("/api/workspaces/ws-one/tasks/shared-id").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON).content("{\"values\":{\"task\":\"only one\"}}"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/workspaces/ws-two/tasks"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void legacyImportAddsMissingTasksWithoutOverwritingDatabaseEdits() throws Exception {
		String legacy = """
				{"workspaces":[{"id":"migration-ws","name":"Migrated","kind":"trade",
				"referenceDate":"2026-12-10","columns":[{"id":"task","name":"Task","type":"text"}],
				"tasks":[{"id":"legacy-task","values":{"task":"local copy"}}]}]}
				""";
		mockMvc.perform(post("/api/workspaces/import").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON).content(legacy))
				.andExpect(status().isNoContent());
		mockMvc.perform(put("/api/workspaces/migration-ws/tasks/legacy-task").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"values\":{\"task\":\"database edit\"}}"))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/workspaces/import").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
					.contentType(MediaType.APPLICATION_JSON).content(legacy))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/workspaces/migration-ws/tasks"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].values.task").value("database edit"));
	}
}
