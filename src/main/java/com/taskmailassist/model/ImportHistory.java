package com.taskmailassist.model;

public record ImportHistory(String id, String fileName, String workspaceId, String importedAt,
        String importMode, int insertedCount, int updatedCount, int unchangedCount,
        int skippedCount, int errorCount, String result) { }
