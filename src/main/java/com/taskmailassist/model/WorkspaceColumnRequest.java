package com.taskmailassist.model;

public record WorkspaceColumnRequest(
		String id,
		String name,
		String type,
		Object options,
		Boolean required,
		Integer position,
		Boolean visible) {
}
