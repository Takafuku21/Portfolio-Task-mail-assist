# TaskMail Assist Phase 4 開発報告

作成日: 2026-12-10

## 開発前の状態

- Java 17、Spring Boot 4.0.10、MyBatis、ファイル永続型H2を使用。ワークスペース、安定したカスタム列ID、タスクのJSON値、Phase 3の型検証は実装済み。
- 画面側にはブラウザー内で処理するExcel/CSVの試作があった。サーバー側のExcel/CSV解析、照合キーによる差分更新、マッピング履歴、取込履歴、Excel生成APIは未実装。
- Java・Spring Bootのバージョン、既存の`workspaces`・`workspace_columns`・`tasks`テーブルは変更せずに拡張。

## 実装内容

- `.xlsx`アップロード、シート選択、1始まりのヘッダー行指定、列名と先頭20行の表示、空白行スキップ、ワークスペース選択（現在の画面で選択中のもの）、プレビュー、確認後の取込、キャンセル。
- UTF-8、UTF-8 BOM、Windows-31JのCSV読み込み。XLSXではPOIの`DataFormatter`を使い、文字列形式の受注番号・商品コードの先頭ゼロを保持。
- 列名による自動マッピング、SAP Sales Order列名の候補対応、手動変更、取込除外、新規カスタム列追加。マッピングは列名ではなくカスタム列内部IDで保存。
- マッピング設定の保存、再利用、名称変更、削除。列順が変わったファイルでは保存したヘッダー名を照合して復元。
- 新規追加、既存更新、Upsert。単一・複合キー、空欄上書きの選択、変更前後差分、重複キー検出、変更なしの更新省略、手入力値の保持、ワークスペース単位の照合を実装。
- Phase 3の必須・数値・日付・選択肢・メール・URL等の検証を再利用。不正行があれば既定で全体を中止し、明示的に選んだ場合だけ正常行を反映。エラー一覧はCSVでダウンロード可能。
- CSV/Excel出力、表示列または全列の出力、検索語・タスクIDによる範囲指定、列名・表示順、ヘッダー固定、オートフィルター、日付/数値書式、数式インジェクション対策を追加。
- ワークスペース設定に基づく空のExcelひな形・サンプル付きひな形を生成。選択肢の入力規則は選択肢が50件未満の場合に設定。
- ファイル本体を永続保存せず、取込履歴のみH2に記録。処理はSpringのトランザクション内で実行。
- 上限: 10 MB、10,000データ行、200列。`.xlsx`と`.csv`に対応し、旧`.xls`は対象外。

## Dependencies

| Dependency | Version | 理由 |
|---|---:|---|
| Apache POI `poi-ooxml` | 6.0.0 | XLSXの読み書き。公式情報でJDK 17以上が最小要件と確認し、既存Java 17に適合。 |
| Apache Commons CSV | 1.14.1 | RFC形式の引用符・改行を含むCSV読み書き。Java 8以上に対応。 |

Apacheのリリース情報: [POI 6.0.0](https://poi.apache.org/download.cgi), [POIのJava要件](https://poi.apache.org/), [Commons CSVリリース履歴](https://commons.apache.org/proper/commons-csv/changes.html)。Python、Docker、外部Excelアプリは使用しない。

## データベース変更

`schema.sql`に次のテーブルと索引を追加。`CREATE TABLE IF NOT EXISTS`を使い、既存データは削除・再作成しない。

- `import_mapping_profiles`: ワークスペース、設定名、元ヘッダーJSON、列IDベースのマッピングJSON。
- `import_histories`: ファイル名、ワークスペース、日時、モード、登録/更新/変更なし/スキップ/エラー件数、結果。
- 両テーブルは`workspaces.id`を外部キーとして参照し、ワークスペース削除時に設定・履歴を削除。
- アップロードファイルそのものは保存しない。

## 作成・変更したファイル

**変更**: `pom.xml`、`src/main/resources/application.properties`、`src/main/resources/schema.sql`、`TaskService.java`、`WorkspaceService.java`、`WorkspaceController.java`、`src/main/resources/templates/index.html`、`src/main/resources/static/js/taskmail-persistence.js`、本報告書。

**追加**: `ImportMapper.java`、`ImportHistory.java`、`ImportMappingProfile.java`、`ImportOptions.java`、`SpreadsheetService.java`、`ImportController.java`、`src/main/resources/static/js/taskmail-phase4.js`、`SpreadsheetServiceTests.java`、4件のSAP形式サンプル・エラーXLSX。

## API

- `POST /api/workspaces/{workspaceId}/imports/inspect`: ファイル解析とシート・ヘッダー・行プレビュー。
- `POST /api/workspaces/{workspaceId}/imports/preview`: 取込モード、マッピング、照合キーに基づく件数・差分・エラー。
- `POST /api/workspaces/{workspaceId}/imports/execute`: ファイルを再解析し、トランザクションで適用。
- `GET/POST /api/workspaces/{workspaceId}/imports/profiles`、`DELETE .../profiles/{id}`: マッピング設定管理。
- `GET /api/workspaces/{workspaceId}/imports/history`: 取込履歴。
- `GET /api/workspaces/{workspaceId}/imports/export?format=csv|xlsx`: CSV/Excel出力。`ids`を複数指定可能。
- `GET /api/workspaces/{workspaceId}/imports/template?sample=true|false`: Excelひな形。
- `POST /api/workspaces/{workspaceId}/columns`: 取込マッピング用のカスタム列追加。

## サンプルファイル

すべて架空データ。プロジェクトルートに保存。

- [SAP_Sales_Order_sample.xlsx](../SAP_Sales_Order_sample.xlsx): 20件。
- [SAP_Sales_Order_update.xlsx](../SAP_Sales_Order_update.xlsx): 納期・残数量の変更、変更なし、同じ受注番号の別明細、新規明細を含む。ファイルにない明細は削除しない。
- [SAP_Sales_Order_error_duplicate.xlsx](../SAP_Sales_Order_error_duplicate.xlsx): 複合キー重複。
- [SAP_Sales_Order_error_invalid_date.xlsx](../SAP_Sales_Order_error_invalid_date.xlsx): 不正日付。

## テスト結果

`./mvnw.cmd test -q`を実行し、17テストすべて成功（失敗0、エラー0）。Phase 1–3既存テスト、DB再起動テスト、コントローラーテストに加え、次を検証。

- UTF-8 BOMおよびWindows-31J CSV、日本語文字、先頭ゼロ、複合キーUpsert、納期・数量変更、変更なし、メモ保持、元ファイルから消えた行を維持。
- 重複キーと不正日付の検出、既定時の全体ロールバック、正常行のみ取込を選択した時の部分反映。
- XLSXサンプル解析、Excelひな形生成、CSV出力、マッピング設定の作成・取得・削除。
- テストは`src/test/resources/application-test.properties`のH2インメモリDBを利用し、開発用H2ファイルは使用しない。

ブラウザーのE2E操作は自動化していない。実行環境にNode.jsがなく、画面の手動確認は利用者側で必要。

## 手動確認

1. `./mvnw.cmd spring-boot:run`で起動し、`http://localhost:8080`を開く。
2. 対象ワークスペースを選び「Excel取込・出力」を開く。`SAP_Sales_Order_sample.xlsx`を解析し、ヘッダー行・列マッピングを確認する。
3. 注文IDと明細IDに相当する列を複合照合キーに選び、Upsertのプレビューを確認してから実行。
4. `SAP_Sales_Order_update.xlsx`で納期・残数量差分、変更なし件数、新規明細、既存メモの保持を確認。
5. 重複キー・不正日付ファイルでは実行ボタンが無効になることを確認。正常行のみ取込を明示したときの部分反映も確認。
6. 空/サンプルひな形、CSV/Excel出力、隠し列、キーワード出力、タスクID指定出力、英語表示を確認。

## H2 Console確認SQL

接続先は`application.properties`のJDBC URL、ユーザー`sa`、空パスワード。

```sql
SELECT id, workspace_id, name, source_headers_json, mapping_json
FROM import_mapping_profiles ORDER BY workspace_id, name;

SELECT id, workspace_id, file_name, imported_at, import_mode,
       inserted_count, updated_count, unchanged_count, skipped_count, error_count, result
FROM import_histories ORDER BY imported_at DESC;

SELECT workspace_id, task_id, values_json, updated_at
FROM tasks WHERE workspace_id = '対象ワークスペースID'
ORDER BY updated_at DESC;
```

## 未実装・Phase 5候補

- タスク一覧画面で現在選択中の行・複数フィルターを、出力画面へ自動引き継ぐ連携。現状は出力画面で全件、全文検索語、タスクIDを指定。
- ブラウザーE2E、各対応ブラウザーとスマートフォンでの操作確認。
- 50件以上の選択肢に対する補助シート式プルダウン、非常に大きいXLSXでのメモリー使用量評価。
- エラー一覧のXLSX形式、日時/複数選択肢の入力形式ガイド。
- 失敗・中止した試行の履歴記録。現状の履歴は取込成功と明示選択された部分取込を記録。
