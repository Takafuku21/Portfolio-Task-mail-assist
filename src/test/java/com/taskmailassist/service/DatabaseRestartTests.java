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
		return new SpringApplicationBuilder(TaskMailAssistApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.main.banner-mode=off", "--spring.datasource.url=" + jdbcUrl,
						"--spring.datasource.username=sa", "--spring.datasource.password=",
						"--spring.sql.init.mode=always", "--spring.h2.console.enabled=false",
						"--logging.level.root=ERROR");
	}
}
