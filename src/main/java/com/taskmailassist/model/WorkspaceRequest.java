package com.taskmailassist.model;

import java.time.LocalDate;
import java.util.List;

public record WorkspaceRequest(
		String name,
		String kind,
		LocalDate referenceDate,
		List<WorkspaceColumnRequest> columns) {
}
