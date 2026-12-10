package com.taskmailassist.model;

import java.util.List;

public record MigrationRequest(List<LegacyWorkspaceRequest> workspaces) {
}
