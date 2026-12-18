package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.taskmailassist.TaskMailAssistApplication;
import com.taskmailassist.mapper.WorkspaceMapper;
import com.taskmailassist.model.TaskWriteRequest;
import com.taskmailassist.model.WorkspaceRequest;

@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
class DatabaseRestartTests {
	@TempDir
	Path tempDirectory;

	@Test
	void fileDatabaseKeepsTasksAfterApplicationContextRestart() {
		String databasePath = tempDirectory.resolve("restart-check").toAbsolutePath().toString().replace('\\', '/');
		String jdbcUrl = "jdbc:h2:file:" + databasePath
				+ ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE";

		try (ConfigurableApplicationContext first = start(jdbcUrl)) {
			first.getBean(WorkspaceService.class).upsert("restart-ws",
					new WorkspaceRequest("Restart test", "trade", LocalDate.of(2026, 12, 10), List.of()));
			first.getBean(TaskService.class).save("restart-ws", "restart-task",
					new TaskWriteRequest(Map.of("task", "永続化を確認")));
		}

		try (ConfigurableApplicationContext restarted = start(jdbcUrl)) {
			assertThat(restarted.getBean(TaskService.class).list("restart-ws", null))
					.extracting("id")
					.containsExactly("restart-task");
		}
	}

	@Test
	void phase5ContactsTemplatesAndDraftsSurviveApplicationContextRestart() throws Exception {
		String databasePath = tempDirectory.resolve("phase5-restart-check").toAbsolutePath().toString().replace('\\', '/');
		String jdbcUrl = "jdbc:h2:file:" + databasePath + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE";
		String contactId, templateId, documentId, draftId;
        byte[] savedDocument;
		try (ConfigurableApplicationContext first = start(jdbcUrl)) {
			first.getBean(WorkspaceService.class).upsert("phase5-restart", new WorkspaceRequest("Phase 5", "general", LocalDate.of(2026, 12, 14), List.of()));
			var phase5 = first.getBean(Phase5Service.class);
			assertThat(phase5.contacts("phase5-restart", null, null)).hasSize(16);
			contactId = String.valueOf(phase5.contacts("phase5-restart", null, null).get(0).get("id"));
			var template = phase5.saveTemplate("phase5-restart", "", Map.of("name", "Restart template", "kind", "email", "subject", "Persisted", "body", "Snapshot"));
			templateId = String.valueOf(template.get("id"));
			var savedDraft=phase5.saveDraft("phase5-restart", "", Map.of("templateId", templateId, "recipientId", contactId, "to", "contact@example.com", "subject", "Saved", "body", "Unchanged snapshot", "taskIds", List.of("R-1")));
            var library=first.getBean(DocumentTemplateService.class);library.library("phase5-restart");
            first.getBean(TaskService.class).save("phase5-restart","R-1",new TaskWriteRequest(Map.of()));
            var generate=first.getBean(DocumentGenerationService.class);
            var req=new com.taskmailassist.model.DocumentSpec.Request("sample-1-ja",List.of("R-1"),Map.of(),Map.of("recipient",contactId),Map.of(),"TEST-1","");
            var preview=(DocumentGenerationService.Preview)generate.build("phase5-restart",req,false);
            var confirmed=new com.taskmailassist.model.DocumentSpec.Request(req.templateId(),req.taskIds(),req.recipients(),req.parties(),req.inputs(),req.manualNumber(),preview.confirmation());
            documentId=((List<?>)generate.build("phase5-restart",confirmed,true)).get(0).toString();
            savedDocument=(byte[])first.getBean(com.taskmailassist.mapper.DocumentMapper.class).download("phase5-restart",documentId).get("content");
            draftId=first.getBean(DocumentStorageService.class).newDraft("phase5-restart",documentId);
		}
		try (ConfigurableApplicationContext restarted = start(jdbcUrl)) {
			var phase5 = restarted.getBean(Phase5Service.class);
            var documents=restarted.getBean(com.taskmailassist.mapper.DocumentMapper.class);
            assertThat((byte[])documents.download("phase5-restart",documentId).get("content")).isEqualTo(savedDocument);
            assertThat(documents.attachments("phase5-restart",draftId)).hasSize(1);
			assertThat(phase5.contacts("phase5-restart", null, null)).hasSize(16);
			assertThat(phase5.templates("phase5-restart")).extracting("id").contains(templateId);
			assertThat(phase5.drafts("phase5-restart")).extracting("body").contains("Unchanged snapshot");
		}
	}

	@Test
	void oldFileSchemaGainsVisibilityWithoutLosingRows() throws Exception {
		String path = tempDirectory.resolve("old-schema").toAbsolutePath().toString().replace('\\', '/');
		String jdbcUrl = "jdbc:h2:file:" + path
				+ ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE";
		try (var connection = DriverManager.getConnection(jdbcUrl, "sa", "");
				var statement = connection.createStatement()) {
			statement.execute("CREATE TABLE workspaces (id VARCHAR(64) PRIMARY KEY, name VARCHAR(200) NOT NULL, kind VARCHAR(40) NOT NULL, reference_date DATE NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
			statement.execute("CREATE TABLE workspace_columns (workspace_id VARCHAR(64) NOT NULL, column_id VARCHAR(100) NOT NULL, name VARCHAR(200) NOT NULL, data_type VARCHAR(40) NOT NULL, options_json TEXT NOT NULL, is_required BOOLEAN NOT NULL DEFAULT FALSE, position INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (workspace_id, column_id))");
			statement.execute("CREATE TABLE tasks (workspace_id VARCHAR(64) NOT NULL, task_id VARCHAR(128) NOT NULL, values_json TEXT NOT NULL, searchable_text TEXT NOT NULL DEFAULT '', created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (workspace_id, task_id))");
			statement.execute("INSERT INTO workspaces (id,name,kind,reference_date) VALUES ('legacy','Legacy','general',DATE '2026-12-10')");
			statement.execute("INSERT INTO workspace_columns (workspace_id,column_id,name,data_type,options_json,is_required,position) VALUES ('legacy','task','Task','text','[]',FALSE,0)");
			statement.execute("INSERT INTO tasks (workspace_id,task_id,values_json,searchable_text) VALUES ('legacy','old-task','{\"task\":\"kept\"}','kept')");
		}
		try (ConfigurableApplicationContext application = start(jdbcUrl)) {
			assertThat(application.getBean(WorkspaceMapper.class).findColumns("legacy").get(0).visible()).isTrue();
			assertThat(application.getBean(TaskService.class).detail("legacy", "old-task").values())
					.containsEntry("task", "kept");
		}
	}

	private ConfigurableApplicationContext start(String jdbcUrl) {
		ConfigurableApplicationContext context = new SpringApplicationBuilder(TaskMailAssistApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.profiles.active=test", "--spring.main.banner-mode=off", "--spring.datasource.url=" + jdbcUrl,
						"--spring.datasource.username=sa", "--spring.datasource.password=",
						"--spring.sql.init.mode=always", "--spring.h2.console.enabled=false",
						"--logging.level.root=ERROR");
		org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
				new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
						"test-admin", "", java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN"))));
		return context;
	}
}
