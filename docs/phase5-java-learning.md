# Phase 5 Java / Spring Boot 学習ノート

## リクエストの流れ

Phase 5の主要な処理は `Phase5Controller` → `Phase5Service` → `Phase5Mapper` の順に進みます。

- **Controller** (`web/Phase5Controller.java`): URL、HTTPメソッド、JSON入出力を担当します。例: `POST /api/workspaces/{workspaceId}/phase5/contacts` を `createContact` が受けます。画面の都合をDB SQLに混ぜません。
- **Service** (`service/Phase5Service.java`): 入力検証、ワークスペース境界確認、テンプレート置換、グループ分割、関連付けを担当します。複数テーブルを書き換えるメソッドには `@Transactional` を付けています。
- **Mapper** (`mapper/Phase5Mapper.java`): MyBatisのSQLを定義し、H2に対する登録・検索・更新・削除を担当します。IDとworkspace IDの両方で絞るSQLにより、別ワークスペースの行に触れないようにしています。
- **Model / DTO**: 既存機能では `WorkspaceRecord` や `TaskResponse` のrecordが型のある入出力を表します。Phase 5の追加属性はユーザーが任意項目を加えられるよう `Map<String,Object>` とJSON payloadで受け、表引きに必要な内部ID・会社コード・メール等は専用列に置いています。API拡張時は専用recordへ段階的に移すのが次の改善です。

## 文字列置換と安全性

`Phase5Service.render` は `{{column:カラムID}}` を正規表現で探し、ワークスペースに存在する列だけを値へ置換します。Javaコードや式として評価する処理はありません。`{{task_table}}` は選択タスクのIDと列をプレーンテキストの行にします。未知の変数や削除済み列は `validateVariables` / `render` でエラーになります。

件名・本文はプレーンテキストとして扱います。画面は `taskmail-phase5.js` の `esc` でHTML特殊文字をエスケープして表示します。`mailto:` はユーザー端末のメールアプリを開くための補助で、実送信結果を知ることはできません。

## List、Map、Stream API

- `List<Map<String,Object>>` は、検索結果の複数行を扱う型です。連絡先一覧やテンプレート一覧で使用します。
- `Map<String,Object>` はJSONオブジェクトに近いキーと値の集合です。たとえば `payload` に `companyName` や利用者が追加した属性を保持します。
- Stream APIは `contacts` の検索・分類フィルター、`resolveMappings` の完全一致検索などに使います。`filter` は対象を絞り、`map` はDB行をAPI表示形へ変換します。

## 宛先別のグループ化

`Phase5Service.generate` は `LinkedHashMap<String,List<TaskResponse>>` を使います。キーは利用者が選んだグループ列の値、値はその宛先のタスク一覧です。ループ中に `computeIfAbsent` でリストを作り、同じキーのタスクをまとめます。曖昧な会社名の部分一致で連絡先を選ばず、グループ値が連絡先IDと一致する場合だけ宛先にします。商品コードと連絡先の完全一致候補は `/mappings/resolve` で選べます。

## SQLのJOIN、主キー、外部キー

Phase 5のテーブルは `workspaces.id` に外部キーでつながります。`contacts.id` と `message_templates.id` は名前が変わっても維持する主キーです。`contact_product_mappings` は `(workspace_id, contact_id, product_key)` の複合主キーで多対多関連を表現します。現在の候補検索は連絡先行をIDで引いています。将来、候補一覧の検索条件を拡張する場合は `contact_product_mappings JOIN contacts ON ...` によって内部IDで関連データを取得できます。

## トランザクションと例外

`@Transactional` は複数の更新を一まとまりにし、途中で例外が出た場合に更新をロールバックします。`ResponseStatusException` は入力不正をHTTP 400、存在しないワークスペース等をHTTP 404へ変換します。Serviceで検証することで、ブラウザーを介さないAPI呼び出しにも同じ規則を適用します。

メール形式、件名上限、改行を含むヘッダー、許可画像形式/容量/寸法、ワークスペース内の参照先などをサーバー側で検査します。重複メールや会社コードは登録を拒否せず、一覧のwarningとして示します。

## 主な学習用メソッド

| クラス・メソッド | 学べる内容 |
| --- | --- |
| `Phase5Controller.createContact` | REST APIからServiceへ渡す |
| `Phase5Service.saveContact` | バリデーション、ID生成、JSON payload、トランザクション |
| `Phase5Mapper.addContact` / `updateContact` | MyBatisのパラメーターとSQL |
| `Phase5Service.render` | 安全なプレースホルダー置換 |
| `Phase5Service.generate` | List/Mapと宛先別グループ化 |
| `Phase5Service.resolveMappings` | 内部IDを用いた完全一致の関連検索 |
| `Phase5Service.saveDraft` | 内容をスナップショットとして保存 |

現在の実装はテンプレート、連絡先、下書きなどをJSON payloadでも保存します。将来PostgreSQLへ移行するときは、H2専用の `MERGE` をPostgreSQLの `INSERT ... ON CONFLICT` に置き換え、日時型、インデックス、JSON列の方針を移行スクリプトで定義してください。
