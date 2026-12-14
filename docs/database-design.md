# TaskMail Assist データベース設計

## 保存方法と移行方針

現行v2.8は、`taskmail-custom-prototype-v2`という1つのLocalStorageキーにワークスペース、タスク、列、連絡先、テンプレート、履歴、外観などをJSONで保存します。JavaScriptがデータの読み書きを行い、これまでH2とMyBatisは画面データの保存に使われていませんでした。

第2段階ではワークスペース、カスタム列定義、タスクだけをH2ファイルDBに保存します。既存LocalStorageのキーやデータは削除せず、初回起動時にワークスペース・列・タスクをIDで取り込みます。ブラウザー側に移行済みマーカーを保持し、自動取込は初回のみ行います。取込APIは再実行可能で、既にDBにあるタスクをLocalStorageの古い値で上書きしません。DBから読み込んだタスクを既存JavaScriptの形式（`{ id, values: { columnId: value } }`）に戻すため、現行の画面・列ID・検索・帳票機能を維持できます。

未移行の連絡先、メール／書類テンプレート、履歴、タイマー、ルール、外観、画面言語設定はLocalStorageに残ります。別ブラウザーや別ユーザー間の分離・同期は提供しません。

## 実装済みテーブル

| テーブル | 役割・主要カラム | キー・関係 |
| --- | --- | --- |
| `workspaces` | `id VARCHAR(64)`, `name VARCHAR(200)`, `kind VARCHAR(40)`, `reference_date DATE`, `created_at`, `updated_at` | `id`主キー |
| `workspace_columns` | `workspace_id`, `column_id`, `name`, `data_type`, `options_json TEXT`, `is_required BOOLEAN`, `is_visible BOOLEAN`, `position INTEGER` | `(workspace_id, column_id)`複合主キー。`workspace_id`は`workspaces.id`参照、削除時CASCADE |
| `tasks` | `workspace_id`, `task_id`, `values_json TEXT`, `searchable_text TEXT`, `created_at`, `updated_at` | `(workspace_id, task_id)`複合主キー。`workspace_id`は`workspaces.id`参照、削除時CASCADE |

`values_json`は列の内部IDをキーにした値Mapです。利用者が列名を変えても値のキーは変わりません。`searchable_text`は検索用の派生値です。数量などの型検証は現在の画面で行い、今後API側の列定義検証を拡充します。

## 将来追加するテーブル

すべての利用データに`workspace_id`を持たせ、他ワークスペースのデータとの混在を防ぎます。外部参照キーは文字列、数量や金額は`DECIMAL`、日付は`DATE`、日時は`TIMESTAMP`、柔軟な条件・項目群は`TEXT`のJSON表現を基本とします。PostgreSQL移行時はDB作成スクリプトと接続設定を差し替えます。

| テーブル | 主なカラム・役割 | 主キー・外部キー |
| --- | --- | --- |
| `address_book_entries` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `company VARCHAR(200)`, `name VARCHAR(200)`, `role VARCHAR(40)`, `email VARCHAR(320)`, `language VARCHAR(8)`, `active BOOLEAN`, `favorite BOOLEAN`, `created_at TIMESTAMP`, `updated_at TIMESTAMP`。会社・担当者を含む宛先帳 | `id`; `workspace_id`→workspaces |
| `email_templates` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `name VARCHAR(200)`, `category VARCHAR(80)`, `language VARCHAR(8)`, `subject VARCHAR(500)`, `body TEXT`, `required_keys TEXT`, `version INTEGER`, `active BOOLEAN`, `created_at TIMESTAMP`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces |
| `document_templates` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `name VARCHAR(200)`, `document_type VARCHAR(80)`, `language VARCHAR(8)`, `definition_json TEXT`, `version INTEGER`, `active BOOLEAN`, `created_at TIMESTAMP`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces |
| `activity_history` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `kind VARCHAR(40)`, `status VARCHAR(40)`, `recipient_id VARCHAR(64) NULL`, `template_id VARCHAR(64) NULL`, `subject VARCHAR(500)`, `body TEXT`, `created_at TIMESTAMP`。下書き・処理履歴 | `id`; `workspace_id`→workspaces、`(workspace_id, recipient_id)`・`(workspace_id, template_id)`→同ワークスペースの参照先 |
| `timer_settings` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `enabled BOOLEAN`, `interval_seconds INTEGER`, `settings_json TEXT`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces |
| `automation_rules` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `name VARCHAR(200)`, `condition_json TEXT`, `action_json TEXT`, `enabled BOOLEAN`, `created_at TIMESTAMP`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces |
| `workspace_preferences` | `workspace_id VARCHAR(64)`, `ui_language VARCHAR(8)`, `document_language VARCHAR(8)`, `theme VARCHAR(32)`, `appearance_json TEXT`, `updated_at TIMESTAMP` | `workspace_id`主キー兼FK→workspaces |
| `order_lines` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `external_line_key VARCHAR(200)`, `so_no VARCHAR(100)`, `po_no VARCHAR(100)`, `line_no VARCHAR(40)`, `product VARCHAR(300)`, `quantity DECIMAL(18,3)`, `open_quantity DECIMAL(18,3)`, `unit VARCHAR(40)`, `requested_due_date DATE`, `confirmed_due_date DATE`, `status VARCHAR(40)`, `note TEXT`, `created_at TIMESTAMP`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces。`(workspace_id, external_line_key)`一意制約 |
| `shipments` | `id VARCHAR(64)`, `workspace_id VARCHAR(64)`, `mode VARCHAR(40)`, `incoterm VARCHAR(40)`, `awb VARCHAR(100)`, `bl VARCHAR(100)`, `etd DATE`, `atd DATE`, `eta DATE`, `ata DATE`, `customs_status VARCHAR(40)`, `delivery_date DATE`, `created_at TIMESTAMP`, `updated_at TIMESTAMP` | `id`; `workspace_id`→workspaces。`(workspace_id, id)`を中間表参照用に一意化 |
| `shipment_lines` | `workspace_id VARCHAR(64)`, `shipment_id VARCHAR(64)`, `order_line_id VARCHAR(64)`, `shipped_quantity DECIMAL(18,3)` | `(workspace_id, shipment_id, order_line_id)`複合主キー。`(workspace_id, shipment_id)`→shipments、`(workspace_id, order_line_id)`→order_lines |

## ER図

```mermaid
erDiagram
    WORKSPACES ||--o{ WORKSPACE_COLUMNS : configures
    WORKSPACES ||--o{ TASKS : contains
    WORKSPACES ||--o{ ADDRESS_BOOK_ENTRIES : owns
    WORKSPACES ||--o{ EMAIL_TEMPLATES : owns
    WORKSPACES ||--o{ DOCUMENT_TEMPLATES : owns
    WORKSPACES ||--o{ ACTIVITY_HISTORY : records
    WORKSPACES ||--o{ TIMER_SETTINGS : configures
    WORKSPACES ||--o{ AUTOMATION_RULES : configures
    WORKSPACES ||--|| WORKSPACE_PREFERENCES : has
    WORKSPACES ||--o{ ORDER_LINES : tracks
    WORKSPACES ||--o{ SHIPMENTS : tracks
    SHIPMENTS ||--o{ SHIPMENT_LINES : includes
    ORDER_LINES ||--o{ SHIPMENT_LINES : ships
    ADDRESS_BOOK_ENTRIES ||--o{ ACTIVITY_HISTORY : receives
    EMAIL_TEMPLATES ||--o{ ACTIVITY_HISTORY : generates

    WORKSPACES {
        varchar id PK
        varchar name
        varchar kind
        date reference_date
    }
    WORKSPACE_COLUMNS {
        varchar workspace_id PK,FK
        varchar column_id PK
        varchar name
        varchar data_type
        text options_json
        boolean is_required
        boolean is_visible
        integer position
    }
    TASKS {
        varchar workspace_id PK,FK
        varchar task_id PK
        text values_json
        text searchable_text
        timestamp created_at
        timestamp updated_at
    }
    ADDRESS_BOOK_ENTRIES {
        varchar id PK
        varchar workspace_id FK
        varchar company
        varchar role
        varchar email
        varchar language
    }
    EMAIL_TEMPLATES {
        varchar id PK
        varchar workspace_id FK
        varchar language
        text subject
        text body
        integer version
    }
    DOCUMENT_TEMPLATES {
        varchar id PK
        varchar workspace_id FK
        text definition_json
    }
    ACTIVITY_HISTORY {
        varchar id PK
        varchar workspace_id FK
        varchar recipient_id FK
        varchar template_id FK
        timestamp created_at
    }
    TIMER_SETTINGS {
        varchar id PK
        varchar workspace_id FK
        integer interval_seconds
        text settings_json
    }
    AUTOMATION_RULES {
        varchar id PK
        varchar workspace_id FK
        text condition_json
        text action_json
        boolean enabled
    }
    WORKSPACE_PREFERENCES {
        varchar workspace_id PK,FK
        varchar ui_language
        varchar document_language
        text appearance_json
    }
    ORDER_LINES {
        varchar id PK
        varchar workspace_id FK
        varchar so_no
        varchar po_no
        decimal quantity
        decimal open_quantity
        date requested_due_date
        date confirmed_due_date
    }
    SHIPMENTS {
        varchar id PK
        varchar workspace_id FK
        varchar awb
        varchar bl
        date eta
        date ata
    }
    SHIPMENT_LINES {
        varchar shipment_id PK,FK
        varchar order_line_id PK,FK
        decimal shipped_quantity
    }
```

## APIとレイヤー

| レイヤー | 実装内容 |
| --- | --- |
| Controller | `WorkspaceController`: ワークスペース、旧データ取込、タスクCRUDのHTTP API |
| Service | `WorkspaceService`: ワークスペースと列定義の整合性、`TaskService`: JSON変換・タスク検索と保存 |
| Mapper | `WorkspaceMapper`, `TaskMapper`: MyBatisアノテーションSQL |
| Model | API入出力Record、`TaskRecord`、DB読み出しモデル |
| 初期化 | `schema.sql`。H2ファイルDBをPostgreSQL互換モードで起動 |

タスクAPIは`GET/PUT/DELETE /api/workspaces/{workspaceId}/tasks[/{taskId}]`です。ブラウザーは旧形式を維持しており、画面の検索・フィルターや下書き・書類作成との互換を保ちます。

## H2の確認

起動後に <http://localhost:8080/h2-console/> を開き、JDBC URLを`jdbc:h2:file:./data/taskmailassist;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE`、ユーザー名を`sa`、パスワードを空欄にして接続します。H2のデータファイルはプロジェクトの`data/`に作成され、Git管理対象外です。デプロイ先で永続ディスクがない場合は再起動後の永続性が保証されないため、PostgreSQLまたは永続ディスクを接続してください。

## Phase 5 additions

Phase 5 adds only tables using `CREATE TABLE IF NOT EXISTS`; it does not remove or rewrite existing rows. Contacts, categories, templates and drafts are workspace-scoped. Flexible user-defined attributes are stored in `payload_json`; stable references use generated IDs.

```mermaid
erDiagram
  WORKSPACES ||--o{ CONTACT_CATEGORIES : owns
  WORKSPACES ||--o{ CONTACTS : owns
  CONTACT_CATEGORIES o|--o{ CONTACTS : classifies
  WORKSPACES ||--o{ CONTACT_PRODUCT_MAPPINGS : owns
  CONTACTS ||--o{ CONTACT_PRODUCT_MAPPINGS : links
  WORKSPACES ||--o{ MESSAGE_TEMPLATES : owns
  WORKSPACES ||--o{ MESSAGE_DRAFTS : owns
  MESSAGE_TEMPLATES o|--o{ MESSAGE_DRAFTS : source
  CONTACTS o|--o{ MESSAGE_DRAFTS : recipient
  WORKSPACES ||--o| PHASE5_WORKSPACE_INIT : seeds_once
  WORKSPACES ||--o{ TASKS : contains
  WORKSPACES ||--o{ WORKSPACE_COLUMNS : defines
  CONTACTS { varchar id PK; varchar workspace_id FK; varchar category_id FK; varchar company_code; varchar company_name; varchar email; text payload_json }
  CONTACT_CATEGORIES { varchar id PK; varchar workspace_id FK; varchar name; integer position }
  CONTACT_PRODUCT_MAPPINGS { varchar workspace_id PK,FK; varchar contact_id PK,FK; varchar product_key PK; varchar source_column_id }
  MESSAGE_TEMPLATES { varchar id PK; varchar workspace_id FK; varchar name; varchar language; varchar kind; text payload_json }
  MESSAGE_DRAFTS { varchar id PK; varchar workspace_id FK; varchar template_id FK; varchar recipient_id FK; text task_ids_json; text body; text payload_json }
  PHASE5_WORKSPACE_INIT { varchar workspace_id PK,FK; timestamp initialized_at }
```

The one-time marker keeps users from having deleted starter categories or templates silently recreated on the next request. In H2, product mappings currently use `MERGE`; a PostgreSQL migration should replace it with `INSERT ... ON CONFLICT` and use explicit migration scripts.

## Phase 6 additions

Phase 6 uses additive DDL for Office document templates, revision contents, generated file snapshots, and draft attachments. File bytes and metadata are in H2 in the same transaction. Task IDs for a generated document are preserved in its snapshot JSON; there is not yet a normalized generated-document/task join table.

```mermaid
erDiagram
  WORKSPACES ||--o{ DOCUMENT_CATEGORIES : owns
  WORKSPACES ||--o{ DOCUMENT_TEMPLATES : owns
  DOCUMENT_TEMPLATES ||--o{ DOCUMENT_TEMPLATE_VERSIONS : revisions
  DOCUMENT_TEMPLATE_VERSIONS o|--o{ GENERATED_DOCUMENTS : source_revision
  WORKSPACES ||--o{ GENERATED_DOCUMENTS : owns
  MESSAGE_DRAFTS ||--o{ MESSAGE_ATTACHMENTS : attaches
  GENERATED_DOCUMENTS ||--o{ MESSAGE_ATTACHMENTS : file
  WORKSPACES ||--o{ TASKS : owns
  GENERATED_DOCUMENTS }o..o{ TASKS : ids_in_snapshot
  DOCUMENT_CATEGORIES { varchar workspace_id PK,FK; varchar id PK; varchar name }
  DOCUMENT_TEMPLATES { varchar workspace_id PK,FK; varchar id PK; varchar category; integer version; boolean deleted }
  DOCUMENT_TEMPLATE_VERSIONS { varchar workspace_id PK,FK; varchar template_id PK,FK; integer version PK; text config; bytea content }
  GENERATED_DOCUMENTS { varchar workspace_id PK,FK; varchar id PK; varchar template_id FK; integer version FK; varchar filename; bytea content; text snapshot }
  MESSAGE_ATTACHMENTS { varchar workspace_id PK,FK; varchar draft_id PK,FK; varchar document_id PK,FK }
```

`document_templates.version` points to the current revision; `document_template_versions` retains prior configuration and file bytes. `generated_documents` retains the created output plus its input snapshot, so later template/task changes do not mutate a saved file. `message_attachments` is the workspace-scoped join from a Phase 5 draft to a generated or uploaded file. Deleting a generated file removes its attachment links; deleting a template is a soft delete. H2 DDL uses `BYTEA` and some H2 SQL idioms, so a PostgreSQL rollout needs reviewed migrations and mapper SQL adaptation.

## Phase 7 additions (initial implementation)

These tables are additive and workspace-scoped. Conditions and actions are JSON payloads so several ordered items can be linked to one rule without executing user-authored code. Scheduled executions have a unique workspace/dedupe key. Task change events are prepared for Phase 4 integration; event writers are not connected yet.

```mermaid
erDiagram
  WORKSPACES ||--o{ TIMERS : owns
  WORKSPACES ||--o{ REMINDERS : owns
  WORKSPACES ||--o{ NOTIFICATIONS : owns
  WORKSPACES ||--o{ AUTOMATION_RULES : owns
  WORKSPACES ||--o{ AUTOMATION_EXECUTIONS : records
  AUTOMATION_RULES o|--o{ AUTOMATION_EXECUTIONS : runs
  WORKSPACES ||--o{ TASK_CHANGE_EVENTS : records
  TIMERS { varchar id PK; varchar workspace_id FK; varchar task_id; bigint duration_seconds; bigint remaining_seconds; varchar status; timestamp due_at }
  REMINDERS { varchar id PK; varchar workspace_id FK; varchar task_id; timestamp notify_at; boolean enabled; timestamp notified_at }
  NOTIFICATIONS { varchar id PK; varchar workspace_id FK; varchar source_type; varchar source_id; timestamp acknowledged_at }
  AUTOMATION_RULES { varchar id PK; varchar workspace_id FK; varchar trigger_type; text config_json; text conditions_json; text actions_json; boolean enabled; timestamp next_run_at }
  AUTOMATION_EXECUTIONS { varchar id PK; varchar workspace_id FK; varchar rule_id FK; varchar dedupe_key UK; varchar status; integer target_count; integer draft_count }
  TASK_CHANGE_EVENTS { varchar id PK; varchar workspace_id FK; varchar task_id; varchar column_id; text before_value; text after_value; varchar event_key UK }
```

The current `automation_executions.rule_id` is a nullable logical reference rather than a database foreign key, so execution history can survive rule deletion. H2 `TIMESTAMP` fields are interpreted as Asia/Tokyo local business times in this initial version. For PostgreSQL migration, review timezone-aware column types, JSONB, and unique constraint behavior.
