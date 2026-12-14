# TaskMail Assist Phase 7 開発状況報告

作成日: 2026-12-14

## 現状調査と開始時点の分類

Gitの作業ツリーは開始時にクリーンでした。Java 17、Spring Boot 4.0.10、MyBatis、ファイル永続H2を継続しています。`schema.sql`は `CREATE TABLE IF NOT EXISTS` で追加する設計です。Phase 5のメール下書きAPI/Serviceと、Phase 6の書類生成Service/APIは既存実装を確認しました。企画書、機能仕様書、要件定義書のdocx、v2.8元HTML、Web画面、Phase 4〜6レポートと手動テスト、DB設計、Maven/アプリ設定を調査しました。

| 機能 | 開発前の状態 |
|---|---|
| カウントダウン・ルール設定 | ブラウザーJavaScriptとLocalStorageによる試作。`setInterval`判定でページを閉じると停止。 |
| 永続タイマー、サーバー通知 | 未実装。 |
| Java定期実行 | 未実装。 |
| Phase 4の変更前後イベント | 未実装。取込プレビューでは差分を作るが、永続イベントではない。 |
| Phase 5メール下書き | Service/APIに実装済み。明示した宛先とテンプレートで下書きをH2保存。 |
| Phase 6書類生成 | Service/APIに実装済み。自動化ルールからの呼び出しは未接続。 |

Phase 6レポートの29テスト成功、JAR生成、文字化け修正後の実際の状態を確認しました。本Phaseでは29件の既存回帰にPhase 7テスト2件を加え、最後の結果を下に記録します。

変更ファイル: `TaskMailAssistApplication.java`, `schema.sql`, `Phase7Mapper.java`, `Phase7Service.java`, `Phase7Controller.java`, `templates/index.html`, `taskmail-phase7.js`, `Phase7ControllerTests.java`, `docs/database-design.md` と本Phaseの4資料。Dependenciesは追加していません。

## 今回追加した土台

- `@EnableScheduling` と5秒間隔のDB監視を有効化。
- 複数タイマーの作成、開始、一時停止、再開、停止、リセット、削除。残り秒数・終了予定をDBに保存。
- Spring Boot稼働中のタイマー完了処理とアプリ内通知。再起動後は保存済み `due_at` を再確認。
- 通知日時、文面、有効状態、通知済み状態を持つリマインダーCRUD。期限到達時に一度だけ通知し、通知の確認済み操作を提供。
- ワークスペース別ルールCRUD、複数条件、通知/メール下書き/LINE下書き/書類Action型の設定、無効状態での新規保存、有効化、テスト対象一覧、手動実行、実行履歴、ダッシュボード要約。
- ルールの時刻トリガーとして指定日時、間隔、毎日、毎週、毎月を実装。初期値はAsia/Tokyo。
- 条件演算子の安全なallow-listを実装。ユーザー入力コード、SQL、式言語は実行しない。
- 定期実行をイベントログとして保持するH2テーブルを追加。Phase 4取込差分を将来保存する `task_change_events` も追加。
- 外部送信処理は追加していない。生成メールはPhase 5 Service経由でTaskMail Assist内に下書き保存する。

## API

すべて `/api/workspaces/{workspaceId}/phase7` 配下。

| API | 役割 |
|---|---|
| `GET /dashboard` | ルール件数、次回予定、実行履歴、未確認通知件数 |
| `GET/POST /timers`, `POST /timers/{id}/{start\|pause\|resume\|stop\|reset}`, `DELETE /timers/{id}` | タイマー操作 |
| `GET/POST /reminders`, `PUT/DELETE /reminders/{id}` | リマインダーCRUD |
| `GET /notifications`, `POST /notifications/{id}/acknowledge` | 通知一覧・確認済み |
| `GET/POST /rules`, `PUT/DELETE /rules/{id}` | 自動化ルール管理 |
| `POST /rules/{id}/enabled` | 有効/無効 |
| `POST /rules/{id}/test` | 対象タスクを返す。副作用なし |
| `POST /rules/{id}/run` | 手動実行 |
| `GET /executions` | 直近200件の実行履歴 |

ルール例:

```json
{
  "name": "Open task notification",
  "triggerType": "DAILY",
  "config": {"frequency":"DAILY", "time":"09:00"},
  "conditions": [{"columnId":"status-column-id", "operator":"EQ", "value":"Open"}],
  "actions": [{"type":"NOTIFICATION", "title":"Open task", "body":"確認してください"}]
}
```

条件operatorは `EQ`, `NE`, `GT`, `GTE`, `LT`, `LTE`, `CONTAINS`, `NOT_CONTAINS`, `EMPTY`, `NOT_EMPTY`, `OVERDUE`, `CHANGED` です。比較対象は列内部IDです。条件ごとに `join: "AND"` または `join: "OR"` を指定できます。

## DBとER

追加テーブル: `timers`, `reminders`, `notifications`, `automation_rules`, `automation_executions`, `task_change_events`。全てワークスペースFKを持ち、削除はCASCADEです。通知は `(workspace_id, source_type, source_id)`、自動実行は `(workspace_id, dedupe_key)` で重複を抑止します。既存データは削除・初期化しません。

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
  AUTOMATION_EXECUTIONS { varchar id PK; varchar rule_id FK; varchar workspace_id FK; varchar dedupe_key UK; varchar status; integer target_count; integer draft_count }
  TASK_CHANGE_EVENTS { varchar id PK; varchar workspace_id FK; varchar task_id; varchar column_id; text before_value; text after_value; varchar event_key UK }
```

既存Phase 5/6とのERを含む全体図は [database-design.md](database-design.md) に記載しています。

## 制約と未実装

この変更はPhase 7全要件の完成ではなく、永続化・定期監視とAPIの初期実装です。

- UIはまだLocalStorage試作を表示し、Phase 7 APIと接続していません。日本語/英語・スマートフォン向けの実画面は未対応。
- `task_change_events`へのTask/Import確定後イベント保存と、作成/更新/取込完了を起点にしたルール実行は未接続。
- `CHANGED`条件は現状falseを返します。今日からN日以内、値変更、型別演算子制御も未実装。
- Actionは通知、Phase 5の単一タスクメール/LINE下書きまで。宛先別一括分類、Phase 6 Excel/Word書類生成と添付、アクションごとの件数保存は未実装。
- 定期実行の失敗再試行・最大回数、停止期間中の「最新1回/スキップ/手動確認」選択、ルール複製、サンプルルール一括登録は未実装。
- タイマーAction JSONは保存するが、タイマー完了時にActionを評価しません。完了通知のみです。
- 複数アプリインスタンス間のロックは未実装。単一Spring Bootプロセスでの同時実行を前提にします。
- 手動実行の一意キーは毎回異なるため利用者の再クリックを区別しません。スケジュール実行は予定時刻を含むキーで重複抑止します。
- `automation_executions`は実行中INSERT後に成功/失敗UPDATEしますが、プロセス停止時のRUNNING回収、再試行件数増加は未実装。
- ログへメール本文全体は出力しません。実行件数上限は200タスク、Action数は10件です。

## テストとパッケージ化

Phase 7 APIテストはテスト専用H2を利用し、タイマー状態遷移、期限到達通知、Workspace分離、無効初期状態、条件評価、手動通知Action、実行履歴を検証します。

| 実施項目 | 結果 |
|---|---|
| Phase 7専用テスト | 2件成功（最終実行） |
| 全JUnit回帰 | `mvnw.cmd verify -q` 成功。31件、失敗0、エラー0、スキップ0。内訳は既存29件とPhase 7追加2件。 |
| Maven verify / JAR | 成功。`target/taskmail-assist-0.0.1-SNAPSHOT.jar`（約49 MB）を生成。テストMavenプロセス終了後、Javaプロセス2つを確認しましたが、どちらもテスト開始前の開始時刻で、停止していません。 |
| JavaScript構文検査 | 未実施。実行環境にNode.jsがありません。 |
| 実ブラウザー操作、再起動中の実時間待機、外部メール送信なしの確認 | 未実施。API/JUnit検証まで。 |

## H2 Console SQL

```sql
SELECT ID, WORKSPACE_ID, TASK_ID, STATUS, REMAINING_SECONDS, DUE_AT FROM TIMERS ORDER BY CREATED_AT DESC;
SELECT ID, WORKSPACE_ID, TITLE, NOTIFY_AT, ENABLED, NOTIFIED_AT, ACKNOWLEDGED_AT FROM REMINDERS ORDER BY NOTIFY_AT;
SELECT ID, SOURCE_TYPE, TITLE, CREATED_AT, ACKNOWLEDGED_AT FROM NOTIFICATIONS WHERE WORKSPACE_ID='<workspace-id>' ORDER BY CREATED_AT DESC;
SELECT ID, NAME, TRIGGER_TYPE, ENABLED, NEXT_RUN_AT FROM AUTOMATION_RULES WHERE WORKSPACE_ID='<workspace-id>';
SELECT ID, RULE_ID, STATUS, TARGET_COUNT, DRAFT_COUNT, ERROR_REASON, STARTED_AT FROM AUTOMATION_EXECUTIONS WHERE WORKSPACE_ID='<workspace-id>' ORDER BY STARTED_AT DESC;
SELECT TASK_ID, COLUMN_ID, BEFORE_VALUE, AFTER_VALUE, CREATED_AT FROM TASK_CHANGE_EVENTS WHERE WORKSPACE_ID='<workspace-id>' ORDER BY CREATED_AT DESC;
```

## Phase 8への引継ぎ

外部送信とGraph/Gmail接続はこのPhaseでは行いません。Phase 8で認証・権限、メールボックス連携、外部送信確認を設計する際は、下書きと書類を手動確認する承認境界を維持してください。
