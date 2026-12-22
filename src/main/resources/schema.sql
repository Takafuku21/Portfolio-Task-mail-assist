CREATE TABLE IF NOT EXISTS workspaces (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    kind VARCHAR(40) NOT NULL,
    reference_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS app_users (
    id VARCHAR(64) PRIMARY KEY,
    login_id VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(200) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demo_sessions (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL UNIQUE,
    workspace_id VARCHAR(64) NOT NULL UNIQUE,
    started_at TIMESTAMP NOT NULL,
    last_activity_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,
    cleanup_error VARCHAR(1000)
);

ALTER TABLE workspaces ADD COLUMN IF NOT EXISTS owner_user_id VARCHAR(64);
ALTER TABLE workspaces ADD CONSTRAINT IF NOT EXISTS fk_workspaces_owner FOREIGN KEY (owner_user_id) REFERENCES app_users(id) ON DELETE RESTRICT;
CREATE INDEX IF NOT EXISTS idx_workspaces_owner ON workspaces(owner_user_id);

CREATE TABLE IF NOT EXISTS workspace_columns (
    workspace_id VARCHAR(64) NOT NULL,
    column_id VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    data_type VARCHAR(40) NOT NULL,
    options_json TEXT NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    position INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (workspace_id, column_id),
    CONSTRAINT fk_workspace_columns_workspace FOREIGN KEY (workspace_id)
        REFERENCES workspaces (id) ON DELETE CASCADE
);

ALTER TABLE workspace_columns ADD COLUMN IF NOT EXISTS is_visible BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS tasks (
    workspace_id VARCHAR(64) NOT NULL,
    task_id VARCHAR(128) NOT NULL,
    values_json TEXT NOT NULL,
    searchable_text TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (workspace_id, task_id),
    CONSTRAINT fk_tasks_workspace FOREIGN KEY (workspace_id)
        REFERENCES workspaces (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tasks_workspace_updated ON tasks (workspace_id, updated_at);

CREATE TABLE IF NOT EXISTS import_mapping_profiles (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    source_headers_json TEXT NOT NULL,
    mapping_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_import_profiles_workspace FOREIGN KEY (workspace_id)
        REFERENCES workspaces (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS import_histories (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    imported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    import_mode VARCHAR(20) NOT NULL,
    inserted_count INTEGER NOT NULL DEFAULT 0,
    updated_count INTEGER NOT NULL DEFAULT 0,
    unchanged_count INTEGER NOT NULL DEFAULT 0,
    skipped_count INTEGER NOT NULL DEFAULT 0,
    error_count INTEGER NOT NULL DEFAULT 0,
    result VARCHAR(40) NOT NULL,
    CONSTRAINT fk_import_history_workspace FOREIGN KEY (workspace_id)
        REFERENCES workspaces (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_import_history_workspace_date ON import_histories (workspace_id, imported_at DESC);

-- Phase 5: additive tables. Payload JSON preserves extensibility while stable IDs
-- keep references independent from user-editable names.
CREATE TABLE IF NOT EXISTS contact_categories (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    name_en VARCHAR(120) NOT NULL DEFAULT '',
    position INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_contact_categories_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT uq_contact_category_name UNIQUE (workspace_id, name)
);
CREATE TABLE IF NOT EXISTS contacts (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    category_id VARCHAR(64),
    company_code VARCHAR(120),
    company_name VARCHAR(200) NOT NULL,
    contact_name VARCHAR(200) NOT NULL DEFAULT '',
    email VARCHAR(320) NOT NULL DEFAULT '',
    favorite BOOLEAN NOT NULL DEFAULT FALSE,
    position INTEGER NOT NULL DEFAULT 0,
    image_data TEXT,
    payload_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_contacts_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_contacts_category FOREIGN KEY (category_id) REFERENCES contact_categories(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_contacts_workspace_name ON contacts(workspace_id, company_name);
CREATE TABLE IF NOT EXISTS contact_product_mappings (
    workspace_id VARCHAR(64) NOT NULL,
    contact_id VARCHAR(64) NOT NULL,
    product_key VARCHAR(200) NOT NULL,
    source_column_id VARCHAR(100) NOT NULL DEFAULT '',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (workspace_id, contact_id, product_key),
    CONSTRAINT fk_contact_product_contact FOREIGN KEY (contact_id) REFERENCES contacts(id) ON DELETE CASCADE,
    CONSTRAINT fk_contact_product_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS message_templates (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(120) NOT NULL DEFAULT '',
    language VARCHAR(12) NOT NULL DEFAULT 'ja',
    kind VARCHAR(20) NOT NULL DEFAULT 'email',
    favorite BOOLEAN NOT NULL DEFAULT FALSE,
    position INTEGER NOT NULL DEFAULT 0,
    payload_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_message_templates_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS message_drafts (
    id VARCHAR(64) PRIMARY KEY,
    workspace_id VARCHAR(64) NOT NULL,
    template_id VARCHAR(64),
    recipient_id VARCHAR(64),
    subject VARCHAR(1000) NOT NULL DEFAULT '',
    body TEXT NOT NULL,
    language VARCHAR(12) NOT NULL DEFAULT 'ja',
    status VARCHAR(40) NOT NULL DEFAULT 'draft',
    task_ids_json TEXT NOT NULL DEFAULT '[]',
    payload_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_message_drafts_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT fk_message_drafts_template FOREIGN KEY (template_id) REFERENCES message_templates(id) ON DELETE SET NULL,
    CONSTRAINT fk_message_drafts_recipient FOREIGN KEY (recipient_id) REFERENCES contacts(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_message_drafts_workspace_date ON message_drafts(workspace_id, updated_at DESC);
CREATE TABLE IF NOT EXISTS phase5_workspace_init (
    workspace_id VARCHAR(64) PRIMARY KEY,
    initialized_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_phase5_init_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS document_categories (
 workspace_id VARCHAR(64) REFERENCES workspaces(id) ON DELETE CASCADE, id VARCHAR(64), name VARCHAR(150) NOT NULL,
 PRIMARY KEY(workspace_id,id), UNIQUE(workspace_id,name)
);
CREATE TABLE IF NOT EXISTS document_templates (
 workspace_id VARCHAR(64) REFERENCES workspaces(id) ON DELETE CASCADE, id VARCHAR(64), name VARCHAR(180) NOT NULL,
 category VARCHAR(64), language VARCHAR(2) NOT NULL, favorite BOOLEAN NOT NULL, position INTEGER NOT NULL,
 version INTEGER NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(workspace_id,id)
);
CREATE TABLE IF NOT EXISTS document_template_versions (
 workspace_id VARCHAR(64), template_id VARCHAR(64), version INTEGER, config TEXT NOT NULL,
 format VARCHAR(8) NOT NULL, content BYTEA NOT NULL, PRIMARY KEY(workspace_id,template_id,version),
 FOREIGN KEY(workspace_id,template_id) REFERENCES document_templates(workspace_id,id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS generated_documents (
 workspace_id VARCHAR(64) REFERENCES workspaces(id) ON DELETE CASCADE, id VARCHAR(64), template_id VARCHAR(64), version INTEGER,
 doc_number VARCHAR(100), filename VARCHAR(200) NOT NULL, format VARCHAR(8) NOT NULL, size_bytes INTEGER NOT NULL,
 recipient VARCHAR(64) NOT NULL, snapshot TEXT NOT NULL, content BYTEA NOT NULL, status VARCHAR(30) DEFAULT 'active',
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(workspace_id,id), UNIQUE(workspace_id,doc_number), UNIQUE(workspace_id,filename),
 FOREIGN KEY(workspace_id,template_id,version) REFERENCES document_template_versions(workspace_id,template_id,version)
);
CREATE TABLE IF NOT EXISTS message_attachments (
 workspace_id VARCHAR(64), draft_id VARCHAR(64) REFERENCES message_drafts(id) ON DELETE CASCADE, document_id VARCHAR(64),
 PRIMARY KEY(workspace_id,draft_id,document_id),
 FOREIGN KEY(workspace_id,document_id) REFERENCES generated_documents(workspace_id,id) ON DELETE CASCADE
);

-- Phase 7: additive tables. Existing task, draft and document data is preserved.
CREATE TABLE IF NOT EXISTS timers (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, task_id VARCHAR(64),
 duration_seconds BIGINT NOT NULL, remaining_seconds BIGINT NOT NULL, status VARCHAR(20) NOT NULL,
 started_at TIMESTAMP, due_at TIMESTAMP, completed_at TIMESTAMP, action_json TEXT NOT NULL DEFAULT '{}',
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_timers_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_timers_due ON timers(status,due_at);
CREATE TABLE IF NOT EXISTS reminders (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, task_id VARCHAR(64), title VARCHAR(200) NOT NULL,
 body VARCHAR(2000) NOT NULL DEFAULT '', notify_at TIMESTAMP NOT NULL, enabled BOOLEAN NOT NULL DEFAULT TRUE,
 notified_at TIMESTAMP, acknowledged_at TIMESTAMP, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_reminders_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_reminders_due ON reminders(enabled,notified_at,notify_at);
CREATE TABLE IF NOT EXISTS notifications (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, source_type VARCHAR(30) NOT NULL,
 source_id VARCHAR(64) NOT NULL, title VARCHAR(200) NOT NULL, body VARCHAR(2000) NOT NULL DEFAULT '',
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, acknowledged_at TIMESTAMP,
 CONSTRAINT fk_notifications_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT uq_notification_source UNIQUE(workspace_id,source_type,source_id)
);
CREATE TABLE IF NOT EXISTS automation_rules (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, name VARCHAR(200) NOT NULL,
 trigger_type VARCHAR(40) NOT NULL, config_json TEXT NOT NULL DEFAULT '{}', conditions_json TEXT NOT NULL DEFAULT '[]',
 actions_json TEXT NOT NULL DEFAULT '[]', enabled BOOLEAN NOT NULL DEFAULT FALSE, next_run_at TIMESTAMP,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_automation_rules_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS automation_executions (
 id VARCHAR(64) PRIMARY KEY, rule_id VARCHAR(64), workspace_id VARCHAR(64) NOT NULL, trigger_type VARCHAR(40) NOT NULL,
 scheduled_at TIMESTAMP, started_at TIMESTAMP NOT NULL, finished_at TIMESTAMP, status VARCHAR(20) NOT NULL,
 dedupe_key VARCHAR(200) NOT NULL, target_count INTEGER NOT NULL DEFAULT 0, draft_count INTEGER NOT NULL DEFAULT 0,
 document_count INTEGER NOT NULL DEFAULT 0, retry_count INTEGER NOT NULL DEFAULT 0, error_reason VARCHAR(1000),
 CONSTRAINT fk_executions_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT uq_execution_dedupe UNIQUE(workspace_id,dedupe_key)
);
CREATE INDEX IF NOT EXISTS idx_executions_recent ON automation_executions(workspace_id,started_at DESC);
CREATE TABLE IF NOT EXISTS task_change_events (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, task_id VARCHAR(64) NOT NULL,
 source_type VARCHAR(30) NOT NULL, column_id VARCHAR(100), before_value TEXT, after_value TEXT,
 event_key VARCHAR(200) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_change_events_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT uq_change_event UNIQUE(workspace_id,event_key)
);
CREATE INDEX IF NOT EXISTS idx_change_events_ws_date ON task_change_events(workspace_id,created_at DESC);

-- Phase 8: external draft integration. Tokens are encrypted application data and are never sent to JavaScript.
CREATE TABLE IF NOT EXISTS mail_provider_accounts (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, provider VARCHAR(20) NOT NULL,
 account_key VARCHAR(320) NOT NULL, display_email VARCHAR(320) NOT NULL DEFAULT '', mode VARCHAR(20) NOT NULL,
 encrypted_access_token TEXT, encrypted_refresh_token TEXT, token_expires_at TIMESTAMP,
 scopes_json TEXT NOT NULL DEFAULT '[]', status VARCHAR(30) NOT NULL DEFAULT 'CONNECTED',
 last_connected_at TIMESTAMP, last_error VARCHAR(1000), created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_mail_accounts_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT uq_mail_account UNIQUE(workspace_id,provider,account_key)
);
CREATE TABLE IF NOT EXISTS external_draft_mappings (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, draft_id VARCHAR(64) NOT NULL,
 provider VARCHAR(20) NOT NULL, account_id VARCHAR(64) NOT NULL, external_draft_id VARCHAR(320),
 draft_version VARCHAR(128) NOT NULL, status VARCHAR(30) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, error_reason VARCHAR(1000),
 CONSTRAINT fk_external_mapping_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT fk_external_mapping_account FOREIGN KEY(account_id) REFERENCES mail_provider_accounts(id) ON DELETE CASCADE,
 CONSTRAINT uq_external_mapping UNIQUE(workspace_id,draft_id,provider,account_id,draft_version)
);
CREATE INDEX IF NOT EXISTS idx_external_mapping_draft ON external_draft_mappings(workspace_id,draft_id,provider);
CREATE TABLE IF NOT EXISTS external_draft_attachments (
 id VARCHAR(64) PRIMARY KEY, mapping_id VARCHAR(64) NOT NULL, document_id VARCHAR(64), filename VARCHAR(240) NOT NULL,
 size_bytes INTEGER NOT NULL, status VARCHAR(30) NOT NULL, external_attachment_id VARCHAR(320), error_reason VARCHAR(1000),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_external_attachment_mapping FOREIGN KEY(mapping_id) REFERENCES external_draft_mappings(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS mail_integration_histories (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, draft_id VARCHAR(64), provider VARCHAR(20) NOT NULL,
 account_id VARCHAR(64), operation VARCHAR(30) NOT NULL, status VARCHAR(30) NOT NULL, external_draft_id VARCHAR(320),
 attachment_count INTEGER NOT NULL DEFAULT 0, error_reason VARCHAR(1000), created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_mail_history_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE
);
CREATE TABLE IF NOT EXISTS mail_integration_jobs (
 id VARCHAR(64) PRIMARY KEY, workspace_id VARCHAR(64) NOT NULL, draft_id VARCHAR(64) NOT NULL,
 provider VARCHAR(20) NOT NULL, account_id VARCHAR(64) NOT NULL, status VARCHAR(30) NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0, idempotency_key VARCHAR(240) NOT NULL, last_error VARCHAR(1000),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_mail_job_workspace FOREIGN KEY(workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
 CONSTRAINT fk_mail_job_account FOREIGN KEY(account_id) REFERENCES mail_provider_accounts(id) ON DELETE CASCADE,
 CONSTRAINT uq_mail_job_key UNIQUE(workspace_id,idempotency_key)
);

