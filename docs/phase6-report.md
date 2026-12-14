# Phase 6 開発報告

## 実装前の確認

Phase 4 には Apache POI の `poi-ooxml` と Excel/CSV の取込・出力がありましたが、書類ファイルのテンプレート・生成・履歴はありませんでした。Phase 5 のメール下書き API とアドレス帳 API は存在し、TaskMail Assist v2.8 の HTML/JavaScript にはブラウザー内で動く従来の書類画面とテンプレートライブラリがありました。後者はサーバー側書類生成やファイル管理の代わりにはならず、本実装は既存画面を残したまま追加しました。

|領域|Phase 6開始時の状態|
|---|---|
|書類生成|ブラウザー側の既存デモ・PDF/Excel出力は一部あり。サーバー側 Office テンプレート処理は未実装|
|添付|既存画面内のデモ下書き連携はあり。サーバー管理ファイルのアップロード・検証は未実装|
|テンプレート|Phase 5メッセージテンプレートはバックエンド実装済み。Excel/Word書類テンプレートは未実装|
|Phase 4 Excel/CSV|バックエンド実装済み。`poi-ooxml` を確認し再利用|

企画書、機能仕様書、v2.8 HTML、Phase 3/4/5 報告書、DB設計書および pom/properties/schema を確認しました。独立した Excel/Word サンプルファイルは確認できず、Phase 6 の架空サンプルを新規作成しました。プロジェクト上に存在しないファイルはありませんでした（書類サンプルのみ当初なし）。

## 実装した機能

- `.xlsx` と `.docx` のアップロード、シート名/プレースホルダー検査、テンプレート登録・編集・複製・論理削除・検索・分類・お気に入り・順序・改訂履歴・旧改訂ダウンロード。
- 21種類の書類名（日英）を初回テンプレートライブラリ表示時に登録します。テンプレート本体は編集可能な架空 Excel/Word ファイルです。削除は論理削除で、再起動後も初期サンプルの自動再投入はしません。
- Excel の任意セルと固定値、手入力値、日付、アドレス帳項目、タスク列ID、計算値を関連付け。Word は本文・表・ヘッダー・フッターの `{{token}}` を置換し、Runをまたぐトークンを扱います。
- 複数タスク、明細行展開、並べ替え、取引先/任意列グループ分割、宛先の事前選択・確認、必須値警告、確認プレビューを実装。
- `BigDecimal` による数量×単価、小計、値引、税、送料、その他費用、総合計、総数量、重量。通貨不一致を拒否します。為替換算や法令上の税額保証はしません。
- 生成書類履歴、生成時スナップショット、再ダウンロード、複製、削除、アーカイブ、最新タスクからの再生成、メール下書きとの添付連携、外部ファイル添付を実装。
- 添付はメール下書きの登録済み宛先と書類宛先が同一で、Toがアドレス帳と一致する場合のみ許可します。1下書き最大10ファイル。
- ファイルはH2 BLOBに保存し、ファイルシステムやstatic公開領域には置きません。Excel/Wordの生成元は不変の改訂ファイルを使い、生成結果と当時の入力スナップショットを保存します。

## 変更ファイルとDependencies

主な追加ファイル: `DocumentController`, `DocumentMapper`, `DocumentSpec`, `DocumentTemplateService`, `DocumentGenerationService`, `DocumentStorageService`, `ExcelDocumentService`, `WordDocumentService`, `DocumentFiles`, `DocumentLogo`, `DocumentAmounts`, `DocumentCapacityFilter`, `taskmail-documents.js`, `DocumentWorkflowTests`。

主な変更ファイル: `schema.sql`, `index.html`, `Phase5Mapper.java`, `Phase5Service.java`, `taskmail-phase5.js`, `DatabaseRestartTests.java`, `Phase5ControllerTests.java`。

新しいDependencyは追加していません。POIの `poi-ooxml` はPhase 4から利用中です。Spring Boot/Java のバージョンは変更していません。既存のPhase 5機能では、書類が添付された下書きのTo変更を防止する検証も追加しました。

## DBとER

追加テーブル: `document_categories`, `document_templates`, `document_template_versions`, `generated_documents`, `message_attachments`。テンプレートはワークスペースIDと内部ID、各改訂はバージョン複合キー、生成書類はワークスペース/書類IDを主キーとして保存。テンプレート改訂・書類本体はBLOB、設定と生成時入力はJSONテキストです。書類とタスクの対応は生成時スナップショットに対象IDを保存します（専用の多対多明細表は未追加）。

```mermaid
erDiagram
  workspaces ||--o{ document_categories : contains
  workspaces ||--o{ document_templates : contains
  document_templates ||--o{ document_template_versions : revisions
  workspaces ||--o{ generated_documents : owns
  document_template_versions ||--o{ generated_documents : generated_from
  workspaces ||--o{ message_drafts : owns
  message_drafts ||--o{ message_attachments : attaches
  generated_documents ||--o{ message_attachments : attached_file
  workspaces ||--o{ tasks : owns
  generated_documents }o..o{ tasks : task_ids_in_snapshot
```

スキーマ変更は追加のみで、既存テーブルの削除・破壊的変更はありません。DBとバイナリの一貫性を保つため、ファイル本体とメタデータを同一トランザクションのDB BLOBに保存します。別ストレージとDBの二段階更新問題を避け、将来は `DocumentStorageService` をオブジェクトストレージ実装へ差し替えやすい境界にしています。

## API

ベースURLは `/api/workspaces/{ws}/documents`。

|Method|Path|用途|
|---|---|---|
|GET|`/templates`|一覧と初回サンプル登録|
|POST|`/inspect`|Excelシート/Word変数の検査|
|POST|`/templates`|新規登録・改訂保存（multipart）|
|GET|`/templates/{id}`|選択改訂の設定|
|GET|`/templates/{id}/file?version=n`|元ファイルのダウンロード|
|POST|`/templates/{id}/copy`, DELETE `/templates/{id}`|複製・論理削除|
|GET/POST/DELETE|`/categories`|分類管理|
|POST|`/preview`, `/generate`|プレビュー確認・生成保存|
|GET|`/`|書類履歴|
|GET|`/{id}/snapshot`, `/{id}/file`|生成時入力とファイル取得|
|POST/DELETE|`/{id}/copy`, `/{id}`|書類複製・削除|
|POST|`/{id}/archive`, `/{id}/draft`|アーカイブ・新規メール下書き作成|
|GET/POST/PUT/DELETE|`/drafts/{draft}/files`|添付一覧、外部添付、既存書類の添付・解除|

## 画面の使い方

「書類作成」「書類テンプレート」「書類履歴」の各画面にある Office 書類ボタンから開きます。テンプレートを登録し、Excelならシートとセル、Wordなら検出された `{{token}}`、挿入元、明細繰り返し、必須、書式を設定して保存します。作成画面でワークスペースの明細・関係者・テンプレートを選択し、必要に応じてJSON形式の手入力/計算設定を調整します。まずプレビューを行い、各分割書類の宛先を選択し、生成確認を押します。

履歴画面では再ダウンロード、複製、アーカイブ、削除、再生成ができます。下書きを選んで外部ファイルをアップロードするか、宛先が一致する生成書類を添付します。mailtoから添付ファイルが自動的に引き渡されることはありません。Outlook等のアプリへの添付付き下書き保存はPhase 8のGraph API対象です。

## PDF、制約と未実装

PDFは外部添付の検証・保存・ダウンロードのみ対応し、PDF生成やExcel/Wordからの変換は未実装です。Apache PDFBox 3系はJava 8以降を要し、Apache License 2.0で、PDFを新規作成できるためJava 17環境とライセンスは適合します。一方、Officeの印刷レイアウト変換、帳票ページ分割、フォント埋め込みをPOIから忠実に再現するものではありません。日本語書体ファイルを別途確保・埋込しない限り出力保証もできず、PDF機能を今回追加しない判断としました。[PDFBox公式](https://pdfbox.apache.org/)、[公式ダウンロード/Java要件](https://pdfbox.apache.org/download)、[公式依存関係](https://pdfbox.apache.org/3.0/dependencies.html)。

- ファイル上限2 MiB、1メール下書き10ファイル、1生成バッチ25書類/8 MiB。Word/Excelの展開後サイズ、ZIP項目数、XML深度、外部関係、マクロ形式を制限します。最大値の設計では512MB級の小規模環境を意識しましたが、同時に大きなファイルが多数処理される環境の負荷試験は未実施です。
- バイナリはH2 BLOBのためアプリ/DBバックアップに含まれます。永続ボリュームのバックアップと保管期間を運用側で定めてください。H2の本番クラウド永続性は配備先依存です。
- Excelの詳細行拡張は単純な1行ひな形を対象とします。合併セル、印刷範囲、テーブル、図形や詳細行の数式など影響が疑われる場合は処理を中止します。既存のロゴ画像、幅、高さ、罫線、書式、数式は可能な範囲で維持します。Excelロゴ挿入は対応。
- Wordの本文・表・ヘッダー/フッターは対応しますが、複雑なRun構造、入れ子表、変更履歴、SmartArt、埋込みオブジェクト等の完全保持は保証しません。Wordロゴは独立した `{{token}}` 段落でのみ対応。
- 住所等の不足項目はPhase 5連絡先payloadの任意値として扱い、追加列を壊さず利用できます。
- 自動採番は同じ操作バッチIDに基づく `D-...`。請求書番号の連番採番や発行規程は未実装。
- 生成時の関連タスクIDはスナップショットにあり、SQLで直接JOINする専用 `generated_document_tasks` はありません。
- 画像挿入とサンプルデータのDB初期投入、標準テンプレートの自動再作成、ユーザー別認証/権限は未実装。既存ワークスペース共有モデルの範囲で動作します。
- 実書類の業務妥当性、税・通関・会計要件、印刷実機レイアウト、長時間同時実行は利用者確認が必要です。

サンプルファイルは `src/main/resources/portfolio-documents/` の日英テンプレート42件、`samples/phase6/` の完成例7件と `orders.csv` です。後者は架空データで、実在の企業・個人情報を含めません。

## テスト結果

最終 `mvnw verify` は BUILD SUCCESS、Surefire 29件は全て成功（失敗0、エラー0）でした。初回はスモーク確認用に実行中だったJARをWindowsがロックしてrepackageに失敗し、そのプロセスを停止後に再実行して成功しました。Excelセル/書式/型の再読込、Wordの分割Run/表/ヘッダー・フッター、複数タスク分割、通貨不一致、金額、宛先と下書き添付整合性、入力形式/上限/Office外部参照、削除済み列、保存済み内容、DB再起動後の保持、Phase 3/4/5回帰を含みます。ブラウザの実画面スモークではテンプレートから生成したxlsxのダウンロードまで確認しました。MavenはJavaScriptソースを静的解析しないため、画面操作の全組み合わせと全ブラウザでの確認は未実施です。異常系の全列挙ケースが個別テスト済みという意味ではありません。画像破損、DB容量上限、全ブラウザ/Officeアプリ、512MBメモリ負荷、クラウド永続ストレージは未検証です。

## H2 Console確認SQL

```sql
SELECT * FROM DOCUMENT_TEMPLATES WHERE WORKSPACE_ID = '<workspace-id>';
SELECT WORKSPACE_ID, TEMPLATE_ID, VERSION, FORMAT, OCTET_LENGTH(CONTENT) AS BYTES FROM DOCUMENT_TEMPLATE_VERSIONS WHERE WORKSPACE_ID = '<workspace-id>';
SELECT ID, DOC_NUMBER, FILENAME, FORMAT, SIZE_BYTES, RECIPIENT, STATUS, CREATED_AT FROM GENERATED_DOCUMENTS WHERE WORKSPACE_ID = '<workspace-id>';
SELECT A.DRAFT_ID, G.FILENAME, G.SIZE_BYTES FROM MESSAGE_ATTACHMENTS A JOIN GENERATED_DOCUMENTS G ON G.WORKSPACE_ID=A.WORKSPACE_ID AND G.ID=A.DOCUMENT_ID WHERE A.WORKSPACE_ID='<workspace-id>';
```

## 手動確認が必要な操作と次のPhase

Officeで編集したテンプレートをアップロードし、実際の印刷範囲、数式、ロゴ、Wordページ分割を確認してください。各グループの宛先、出力数、金額、税、ファイル名、メール下書きToを確認し、mailtoで添付が渡らない点も確認してください。Phase 7では差分更新を起点とする手動確認付き通知・定期処理を検討します。PDF生成、認証・利用者権限、クラウドオブジェクトストレージ移行、業務別正式帳票検証も後続候補です。
