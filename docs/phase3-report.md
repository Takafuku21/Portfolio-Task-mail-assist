# TaskMail Assist Phase 3 開発報告

作成日: 2026-12-10

## 調査対象と開発前の状態

Java ソース、画面の HTML/CSS/JavaScript、v2.8 の元 HTML、企画書、機能仕様書、要件定義書、`pom.xml`、`application.properties`、`schema.sql`、`docs/database-design.md` を確認した。元資料は変更していない。Java 17、Spring Boot 4.0.10、H2、MyBatis の構成を維持した。

| 状態 | 機能 |
| --- | --- |
| H2 と連携済み | ワークスペースとカラム定義の保存、タスクの登録・一覧・編集・削除・キーワード検索、ワークスペース単位のタスク分離、旧 LocalStorage データの初回取込 |
| JavaScript と LocalStorage のみ | アドレス帳、メール・書類テンプレートと下書き、履歴、タイマー、ルール、外観、表示言語、画面上の Excel 操作 |
| 部分実装 | タスク詳細・複製・フィルター・複数選択、期限表示、カラムの変更・削除、ワークスペース削除。画面機能はあったが、一部の変更を H2 に安全に反映する仕組みが不足していた |
| 未実装 | ログイン、実ファイルの Excel/CSV 取込と列マッピング、外部メール API、PostgreSQL 運用 |

画面の元コードは `taskmail.js` と LocalStorage キー `taskmail-custom-prototype-v2` を引き続き使用する。H2 のタスクとカラム設定を画面から更新する同期処理は `taskmail-persistence.js` が担当する。既存の LocalStorage データは削除していない。

## 実装・改善した機能

- タスク一覧で列を指定した昇順・降順ソート、一括削除、一括ステータス更新、詳細表示、複製、期限超過・期限間近の表示を追加した。既存のキーワード検索、列フィルター、複数選択、登録・編集・削除は維持した。
- API にタスク詳細取得、検索・列フィルター・ソート、一括操作を追加した。タスク値は列の型・必須設定・選択肢に従ってサーバー側で検証する。
- カラム定義は内部 ID で更新する。名称と順序を変えても `tasks.values_json` 内の ID と値を保持する。表示・非表示、日時、複数選択を追加し、既存のテキスト・数値・日付・単一選択・チェックボックス・長文・メール・URL に対応した。
- カラムの削除は確認操作後に専用 API で実行する。対象列の保存済み値も消えることを確認文で伝える。確認されない通常のカラム保存では、要求から欠けた列を DB から自動削除しない。型変更や選択肢削除によって既存の値が不正になる変更は拒否する。
- ワークスペース名の変更・切替・列設定・データ分離を維持し、ワークスペース全体の削除に確認を追加した。最後のワークスペースは画面から削除できない。
- 既存画面の構成と CSS、日本語・英語切替、外観設定、スマートフォン用レイアウトは維持した。Phase 3 の表示要素は追加 JavaScript に分離した。

## DB 設計・移行

`workspace_columns` に `is_visible BOOLEAN NOT NULL DEFAULT TRUE` を追加した。`schema.sql` の `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` により既存行を保持し、既存列は表示状態として初期化する。`workspaces`、`workspace_columns`、`tasks` の主キー・外部キーと `tasks.values_json` の列 ID キーは維持した。将来の PostgreSQL 移行時はこの H2 用 `IF NOT EXISTS` 文を移行スクリプトに置き換える。

```mermaid
erDiagram
    WORKSPACES ||--o{ WORKSPACE_COLUMNS : defines
    WORKSPACES ||--o{ TASKS : contains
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
```

Excel/CSV の列マッピング、定型メール・書類への差し込み、アドレス帳関連付けも `column_id` を参照する方針とする。列の表示名は参照キーに使わない。

## API の追加・変更

| メソッドとパス | 用途 |
| --- | --- |
| `GET /api/workspaces/{workspaceId}/tasks/{taskId}` | タスク詳細 |
| `GET /api/workspaces/{workspaceId}/tasks?search=&sortColumn=&direction=&filterColumn=&filterValue=` | 検索、列フィルター、ソート |
| `POST /api/workspaces/{workspaceId}/tasks/bulk-delete` | `{"ids":["..."]}` による一括削除 |
| `POST /api/workspaces/{workspaceId}/tasks/bulk-status` | `{"ids":["..."],"statusColumnId":"status","status":"..."}` による一括更新 |
| `DELETE /api/workspaces/{workspaceId}/columns/{columnId}` | 確認済み列と保存値の削除 |
| `DELETE /api/workspaces/{workspaceId}` | 確認済みワークスペースの削除 |
| `PUT /api/workspaces/{workspaceId}` | 既存列を ID で更新し、指定されなかった列は保持 |

## 作成・変更したファイル

| 区分 | ファイル |
| --- | --- |
| 作成 | `src/main/java/com/taskmailassist/model/BulkTaskRequest.java`、`src/main/resources/static/js/taskmail-phase3.js`、`src/test/java/com/taskmailassist/service/Phase3ServiceTests.java`、本報告書 |
| 変更 | `WorkspaceMapper.java`、`TaskMapper.java`、`WorkspaceColumn.java`、`WorkspaceColumnRequest.java`、`TaskService.java`、`WorkspaceService.java`、`WorkspaceController.java`、`src/main/resources/schema.sql`、`src/main/resources/static/js/taskmail-persistence.js`、`src/main/resources/templates/index.html`、`WorkspaceControllerTests.java`、`HomeControllerTests.java`、`DatabaseRestartTests.java`、`docs/database-design.md` |

## テスト結果

自動テストは `src/test/resources/application-test.properties` のメモリ H2 を使用する。再起動テストは JUnit の一時ディレクトリ内に専用の H2 ファイルを作る。本番用 `data/taskmailassist.mv.db` は使用しない。

| 確認項目 | 結果 |
| --- | --- |
| タスク CRUD・詳細、検索、フィルター、昇順・降順、一括更新・削除、入力検証 | 自動テスト成功 |
| カラム追加・名称変更・順序変更・表示設定、名称変更後の値保持、明示的な列削除 | 自動テスト成功 |
| ワークスペース間の分離と削除 | 自動テスト成功 |
| H2 ファイルへの保存と Spring Boot コンテキスト再起動後の読込、旧スキーマからの非破壊的移行 | 自動テスト成功 |
| 既存画面・CSS/JavaScript 配信、日本語・英語表示と Phase 3 スクリプト読込 | MockMvc とヘッドレス Chrome で確認 |
| Maven テスト・パッケージ | `./mvnw.cmd verify` 成功 |

自動テストは合計 10 件、失敗・エラー 0 件。ヘッドレス Chrome は専用メモリ DB のアプリを `localhost:18080` で起動して確認した。日本語の「ホーム」と英語の `Home`、Phase 3 読込マーカーを確認した。Chrome の画面操作でも、タスク一覧のソート・一括操作、詳細ダイアログ、複製フォーム、列設定の表示切替・日時・複数選択の入力項目を確認した。画面から新規登録したタスクが H2 側の API でも取得できることを確認した。複雑な保存操作は下記を手動でも確認する。テスト中に発見した、列更新で全列を削除してから再作成する処理と、列削除失敗時に画面だけ進む処理を修正した。

## 利用者による確認

1. `./mvnw.cmd spring-boot:run` で起動し、<http://localhost:8080/> で既存ワークスペースを開く。タスクを登録・編集・複製・削除し、ページ更新と再起動後も結果が残ることを確認する。
2. 列の表示・非表示、名称変更、順序変更、必須化、単一・複数選択の選択肢変更を試す。使用中の選択肢が消せないことと、名称変更後も既存値が見えることを確認する。
3. 列とワークスペースの削除確認を確認する。重要なデータがある場合は先に画面の JSON バックアップを取得する。
4. 画面言語を日本語・英語で切り替え、スマートフォン幅でタスク一覧と設定を確認する。外観設定と、既存のメール・書類・アドレス帳画面も確認する。

## H2 Console での確認

<http://localhost:8080/h2-console/> に開発用の JDBC URL `jdbc:h2:file:./data/taskmailassist;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_ON_EXIT=FALSE`、ユーザー `sa`、空パスワードで接続する。以下は参照のみの SQL。

```sql
SELECT id, name, kind FROM workspaces ORDER BY id;
SELECT workspace_id, column_id, name, data_type, position, is_required, is_visible
  FROM workspace_columns ORDER BY workspace_id, position;
SELECT workspace_id, task_id, values_json FROM tasks ORDER BY workspace_id, task_id;
SELECT workspace_id, COUNT(*) AS task_count FROM tasks GROUP BY workspace_id;
```

## 残る課題と Phase 4

画面は既存の LocalStorage モデルを基に動くため、別ブラウザー・別利用者間の同期、競合解決、認証は未実装。タスク保存も既存の非同期同期方式を使う。DB 接続失敗時は画面の通知を確認する必要がある。業務用の受発注・納期データは現状カスタム列を持つタスクとして扱い、独立した受注・出荷台帳は未実装。

Phase 4 では、DB を表示の基準にする起動時読込と同期状態の明示、業務用の受発注・納期台帳、CSV/Excel の列 ID マッピングと取込検証、テンプレートへの ID ベース差し込み、アドレス帳の DB 化を優先する。メールは下書き作成までとし、自動送信は行わない。
