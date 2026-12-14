# TaskMail Assist Phase 5 開発・テスト報告

作成日: 2026-12-14

## 開発前の実装状況

ソースコード、v2.8元HTML、Phase 3/4レポート、DB設計、`pom.xml`、`application.properties`、`schema.sql`、Java/API、HTML/CSS/JSを確認しました。元HTML/既存画面には連絡先、メール/LINE、テンプレート、下書きの試作があり、`taskmail.js`内でLocalStorageを使っていました。これらはサーバー保存やAPI連携済みではありません。文書テンプレート/書類生成画面は別のクライアント側機能です。

| 機能 | Phase 5開始前 |
| --- | --- |
| Spring Boot、localhost画面、H2/MyBatis | バックエンド実装済み。DBは `./data/taskmailassist` のH2ファイル。 |
| ワークスペース、タスク、カスタム列 | バックエンド実装済み。APIでCRUD、列IDをキーに値を保持。 |
| Excel/CSV取込・出力、列マッピング、複合キーUpsert | Phase 4レポートと `SpreadsheetService` / `ImportController` を確認。バックエンド実装済み。 |
| Excel取込ひな形 | バックエンド実装済み。 |
| アドレス帳、分類、メール/LINEテンプレート、下書き | JavaScript/LocalStorageのみ。サーバー保存未実装。 |
| 宛先別分割、テンプレート変数、プレビュー | JavaScript上の部分実装。サーバーでの検証・生成・永続化なし。 |
| 日本語/英語、外観 | 画面側の言語切替・外観設定を実装済み。Phase 5 APIはテンプレート/宛先データに言語属性を保存。 |
| 変更前後の受注データ履歴 | Phase 4は取込時のプレビュー差分を表示し、取込履歴は件数を保存。変更前後の値そのものを後からメール生成に使える履歴テーブルはありません。 |

企画書、機能仕様書、要件定義書はリポジトリに `.docx` として保存されています。画面上の元実装確認では元HTMLとJSを参照し、Phase 3/4の完了状況はレポートと実装を照合しています。

## 今回の実装

- ワークスペースごとのアドレス帳APIと画面: 登録、一覧、検索、分類絞り込み、詳細/編集、複製、削除、お気に入り、カテゴリ管理、画像登録/変更/削除。
- 会社名、会社コード、担当者、部署、To/CC/BCC、電話、LINE情報、国、言語、取引先分類、商品コード/名、備考を保存。任意追加項目はJSON payloadに保持します。
- メール形式、改行混入、画像MIME/実データ/容量/寸法をサーバー側で検査。重複メール/会社コードは登録を拒否せず一覧に警告します。画像はアプリのH2に保存し、外部へアップロードしません。
- 初回のPhase 5利用時に初期分類11種類、架空連絡先16件（顧客3、海外仕入先3、国内仕入先2、フォワーダー2、乙仲2、倉庫2、社内2）と編集可能なサンプルテンプレート5件を一度だけ作成します。サンプルメールは `example.com`。`phase5_workspace_init` により利用者が消したサンプルを再起動後に自動復元しません。
- 連絡先/商品コード関連付け、任意ワークスペース列IDの保存、完全一致の候補照会APIを追加。複数候補はリストで返します。
- メール/LINEテンプレートの作成、一覧、編集、複製、削除。件名/本文、カテゴリ、言語、種類、宛先欄、お気に入り、順序、任意データを保存します。
- `{{column:<column-id>}}`、`{{task_table}}`、`{{contact_name}}`、`{{company_name}}`、`{{today}}`、`{{signature}}` の文字列置換を実装。任意式やコードは実行しません。複数タスクはテキスト行に整形します。
- 選択タスクを明示列の値でグループ化し、宛先内部IDと一致する連絡先へ分割します。一致しない/曖昧な宛先を自動確定しません。
- 下書きの新規保存、一覧、編集、複製、削除、再利用、関連タスクID、テンプレート/宛先、言語、ステータスを保存。本文はテンプレートやタスクの後日の変更から独立したスナップショットです。
- メール本文コピー、`mailto:` 起動、LINE短文のプレビュー・編集・本文コピーを追加。実送信処理はありません。

## ファイル

**新規**: `Phase5Mapper.java`、`Phase5Service.java`、`Phase5Controller.java`、`taskmail-phase5.js`、`Phase5ControllerTests.java`、本報告、`phase5-manual-test.md`、`phase5-java-learning.md`。

**変更**: `schema.sql`、`WorkspaceService.java`、`templates/index.html`、`DatabaseRestartTests.java`、`docs/database-design.md`。

**未変更**: 元HTML、企画書/機能仕様書/要件定義書、Phase 1〜4既存テーブル定義。Dependenciesは追加していません。Java 17 / Spring Boot 4.0.10 / MyBatis / H2の設定も変更していません。

## DB・ER

追加テーブル: `contact_categories`, `contacts`, `contact_product_mappings`, `message_templates`, `message_drafts`, `phase5_workspace_init`。全て `CREATE TABLE IF NOT EXISTS` で追加し、既存テーブルの削除・破壊的変更はしていません。主キーは内部UUID、ワークスペース外部キーは削除時CASCADE、任意参照のカテゴリ/テンプレート/宛先はSET NULLです。関連付けは連絡先内部IDで保持します。

ER図は [database-design.md](database-design.md#phase-5-additions) に追記しました。テーブル間の関係は `WORKSPACES → CONTACT_CATEGORIES / CONTACTS / MESSAGE_TEMPLATES / MESSAGE_DRAFTS`、`CONTACTS → CONTACT_PRODUCT_MAPPINGS`、`MESSAGE_TEMPLATES → MESSAGE_DRAFTS`、`CONTACTS → MESSAGE_DRAFTS` です。

## API

全て `/api/workspaces/{workspaceId}/phase5` 配下です。

| Method / path | 用途 |
| --- | --- |
| `GET/POST /categories`, `PUT/DELETE /categories/{id}` | 分類の一覧・作成・編集・削除 |
| `GET /contacts?search=&category=`, `GET /contacts/{id}`, `POST /contacts`, `PUT/DELETE /contacts/{id}` | 連絡先CRUDと検索 |
| `POST /contacts/{id}/duplicate` | 複製 |
| `GET/POST /mappings`, `DELETE /mappings?contactId=&productKey=` | 商品/取引先関連付け管理 |
| `GET /mappings/resolve?columnId=&value=` | 列IDと値の完全一致候補を返す |
| `GET/POST /templates`, `PUT/DELETE /templates/{id}`, `POST /templates/{id}/duplicate` | テンプレート管理 |
| `POST /generate` | 指定タスク/テンプレート/宛先からプレビューを生成。保存はしません。 |
| `GET/POST /drafts`, `PUT/DELETE /drafts/{id}`, `POST /drafts/{id}/duplicate` | 下書き管理 |

## 利用方法

- 初回に「アドレス帳」を開くと、初期カテゴリと架空連絡先がワークスペースへ一度だけ登録されます。上部検索と分類で絞り込み、詳細・編集から更新します。
- 「商品関連付け」で対象連絡先、商品コード、一致させる列を選びます。現画面は登録/解除を行い、候補参照は `GET /mappings/resolve` で完全一致検索します。
- 「定型文」でテンプレートを作ります。列挿入ボタンを押してID参照を本文に入れ、メールまたはLINE種類を選びます。
- 「メッセージ作成」で連絡先、テンプレート、タスクを選択してプレビュー生成。分割列は連絡先IDが入っている列を選ぶと宛先別に分けます。内容を編集して保存し、コピーまたはメールアプリを開きます。
- 「履歴」で保存済み下書きの編集/複製/削除と管理ステータスを操作します。

## テスト結果

自動テストはH2メモリDBまたは再起動試験専用の一時ディレクトリを使用します。開発用 `data/taskmailassist` は自動テストに使いません。

| 実施内容 | 結果 |
| --- | --- |
| `mvnw.cmd test` / `mvnw.cmd verify` | 19テスト、失敗0、エラー0、スキップ0（Phase 5を含む全スイート）。`verify` 成功、JAR生成を確認。 |
| Phase 5 API | 連絡先作成、重複警告、不正メール拒否、テンプレート変数、列置換、関連付け候補、生成、下書き保存、ワークスペース不在を確認 |
| ファイルDB再起動 | 連絡先16件、テンプレート、下書きスナップショットの保持を確認 |
| Phase 1〜4回帰 | タスク/画面、Phase 3、Excel/CSV解析、DB再起動の既存自動テストを含めて通過 |
| JavaScript構文チェック | 未実施。実行環境に `node` コマンドがなく、ブラウザーE2E基盤もありません。 |
| 実ブラウザー/Outlook/スマートフォン | 未実施。手動確認が必要です。 |
| 全ての異常系・Phase 4の全Excelシナリオ | 今回の自動テスト対象外。Phase 4レポート既載のテスト結果と、今回のテスト結果を混同していません。 |

`verify` はテスト後にパッケージ工程も実行し、`target/taskmail-assist-0.0.1-SNAPSHOT.jar` の生成を確認しました。

## 未実装・制約

- 初期サンプルは一般的な5件に限り、依頼に挙げられた全業務の日本語/英語テンプレート群は未作成です。
- 任意カラムのフォーマット指定（日付/数値）、空欄警告設定、挿入列順のUI、HTMLテーブル出力、編集可能な列表示名/表示順は未実装。`task_table` はプレーンテキストです。
- 任意業務列から関連付け候補を画面上で複数選択する導線、未登録値一覧、ワンクリック登録、生成中の候補選択は未実装。候補照会APIは提供します。
- 初期の架空サンプルの商品関連付けは例示商品コードを使います。SAP XLSX内の実際のコードを読んで自動関連付けする処理や、インポート済みSAP明細へのサンプル連絡先結合は未実装です。実データ列を選択して関連付けを作成してください。
- ワークスペース間のテンプレート共有、全フィールドの表示/非表示設定、表示順のドラッグ操作、テンプレート検索フィルター、宛先別/日時別/テンプレート別下書きフィルターは未実装。
- 連絡先は初期サンプルと任意データをJSONで保持しますが、連絡先に加えられる任意項目の管理画面/DB正規化はありません。
- 画像はPNG/JPEG/GIFに対応します。画像の切り抜きや複数画像はありません。
- 連続した新規作成リクエストに対する冪等キーはありません。重複登録が必要な共有メールを許可し、警告表示に留めています。
- Phase 4は更新前後の値を永続履歴として保持していません。メール作成では最新のtasks値のみ使い、現在値を過去値として表示しません。履歴が必要ならPhase 6で `task_change_history` に取込トランザクション内でbefore/after JSONを保存する設計が必要です。
- 既存LocalStorageデータをPhase 5の新しいDB APIへ自動移行しません。Phase 1〜4のLocalStorage移行と同様に、連絡先/テンプレートの明示的な移行方法が別途必要です。
- PostgreSQL移行時はH2 `MERGE`、DB型、JSON列、日時、初期化/マイグレーションを移行用SQLへ置換してください。

## 手動確認

`phase5-manual-test.md` に操作手順を保存しました。特に、画像境界条件、実機メールアプリでのmailto挙動、スマートフォン表示、異なる宛先行が混ざらない実データ確認、商品コードの列選択、テンプレート編集後も保存済み本文が不変であることを確認してください。

## H2 Console SQL

```sql
SELECT id, workspace_id, category_id, company_code, company_name, contact_name, email, favorite
FROM contacts ORDER BY workspace_id, position;

SELECT id, workspace_id, name, name_en, position
FROM contact_categories ORDER BY workspace_id, position;

SELECT workspace_id, contact_id, product_key, source_column_id
FROM contact_product_mappings ORDER BY workspace_id, product_key;

SELECT id, workspace_id, name, category, language, kind, favorite, updated_at
FROM message_templates ORDER BY workspace_id, position;

SELECT id, workspace_id, template_id, recipient_id, subject, language, status, task_ids_json, created_at, updated_at
FROM message_drafts ORDER BY updated_at DESC;

SELECT workspace_id, task_id, values_json, updated_at
FROM tasks WHERE workspace_id = '対象workspace ID' ORDER BY updated_at DESC;
```

## Phase 6提案

1. 今回の候補APIを使うタスク明細画面上の宛先候補選択、未登録取引先レポート、選択連絡先のその場登録を実装する。
2. テンプレート編集を列ごとの設定（表示順、日付/数値形式、空欄時の動作、必須値確認）へ拡張し、メール/LINEプレビューと下書き画面を仕上げる。
3. 取込前後の値を含む変更履歴をトランザクション保存し、ユーザーが手動で変更差分を確認してからメールに挿入する。
4. 連絡先/テンプレート/下書きの検索・フィルター、項目表示設定、操作重複防止、実ブラウザーE2E/モバイル確認を追加する。
5. H2→PostgreSQL移行スクリプトを用意して、外部キー・JSON・Upsert互換を検証する。
