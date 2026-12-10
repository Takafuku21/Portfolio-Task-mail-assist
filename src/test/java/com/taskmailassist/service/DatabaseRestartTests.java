package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.taskmailassist.TaskMailAssistApplication;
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

	private ConfigurableApplicationContext start(String jdbcUrl) {
		return new SpringApplicationBuilder(TaskMailAssistApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.main.banner-mode=off", "--spring.datasource.url=" + jdbcUrl,
						"--spring.datasource.username=sa", "--spring.datasource.password=",
						"--spring.sql.init.mode=always", "--spring.h2.console.enabled=false",
						"--logging.level.root=ERROR");
	}
}
