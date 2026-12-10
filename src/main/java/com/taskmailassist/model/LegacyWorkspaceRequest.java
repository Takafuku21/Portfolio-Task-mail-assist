package com.taskmailassist.model;

import java.time.LocalDate;
import java.util.List;

public record LegacyWorkspaceRequest(
		String id,
		String name,
		String kind,
		LocalDate referenceDate,
		List<WorkspaceColumnRequest> columns,
		List<LegacyTaskRequest> tasks) {
}
