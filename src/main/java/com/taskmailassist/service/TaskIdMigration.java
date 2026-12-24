package com.taskmailassist.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Renames persisted task IDs once at startup while preserving task references. */
@Component
public class TaskIdMigration implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public TaskIdMigration(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    @Override
    public void run(ApplicationArguments args) {
        transactions.executeWithoutResult(status -> migrate());
    }

    private void migrate() {
        List<String> workspaces = jdbc.queryForList("SELECT id FROM workspaces ORDER BY id", String.class);
        for (String workspaceId : workspaces) {
            List<String> ids = jdbc.queryForList(
                    "SELECT task_id FROM tasks WHERE workspace_id=? ORDER BY created_at, task_id",
                    String.class, workspaceId);
            Map<String, String> staged = new LinkedHashMap<>();
            for (int i = 0; i < ids.size(); i++) {
                String oldId = ids.get(i);
                String newId = "T" + String.format("%03d", i + 1);
                if (oldId.equals(newId)) continue;
                staged.put(oldId, "TMIG-" + UUID.randomUUID());
            }
            if (staged.isEmpty()) continue;

            staged.forEach((oldId, tempId) -> updateReferences(workspaceId, oldId, tempId));
            staged.forEach((oldId, tempId) -> jdbc.update(
                    "UPDATE tasks SET task_id=? WHERE workspace_id=? AND task_id=?", tempId, workspaceId, oldId));

            int index = 0;
            for (String oldId : ids) {
                String tempId = staged.get(oldId);
                if (tempId == null) { index++; continue; }
                String newId = "T" + String.format("%03d", index + 1);
                updateReferences(workspaceId, tempId, newId);
                jdbc.update("UPDATE tasks SET task_id=? WHERE workspace_id=? AND task_id=?", newId, workspaceId, tempId);
                index++;
            }
        }
    }

    private void updateReferences(String workspaceId, String from, String to) {
        jdbc.update("UPDATE timers SET task_id=? WHERE workspace_id=? AND task_id=?", to, workspaceId, from);
        jdbc.update("UPDATE reminders SET task_id=? WHERE workspace_id=? AND task_id=?", to, workspaceId, from);
        jdbc.update("UPDATE task_change_events SET task_id=? WHERE workspace_id=? AND task_id=?", to, workspaceId, from);
        String fromJson = "\"" + from + "\"";
        String toJson = "\"" + to + "\"";
        jdbc.update("UPDATE message_drafts SET task_ids_json=REPLACE(task_ids_json, ?, ?), payload_json=REPLACE(payload_json, ?, ?) WHERE workspace_id=?",
                fromJson, toJson, fromJson, toJson, workspaceId);
    }
}
