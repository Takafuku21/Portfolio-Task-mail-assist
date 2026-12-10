package com.taskmailassist.model;

public record WorkspaceColumn(
		String id,
		String name,
		String type,
		String optionsJson,
		boolean required,
		int position,
		boolean visible) {
}
