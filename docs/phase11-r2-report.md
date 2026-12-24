# Phase 11-R2 検証報告

2026年12月24日。開始時のコミットは `5859132`、未コミット変更はなし。

## 対象4項目

4項目の実装と主要操作の確認は完了。配布用JARの確認は、変更前から再現するJUnit 3件のため未完了。

| 項目 | 実装 |
| --- | --- |
| デモ受注残 | 7明細。国内外の仕入先、顧客回答、期限超過、倉庫・輸送手配、部分出荷、出荷完了を確認できる。受注数から出荷済数を引いて残数を設定し、希望・確定納期は開始日またはリセット日を基準に設定した。 |
| メール・書類テンプレート | 日英の納期確認・納期回答・出荷依頼を用意。明細の担当者で宛先を分け、本文に必要な列と送信側の署名を出力する。既存42サンプルに加え、デモに報告書・発注書・倉庫作業指示書の日英版を用意した。発注書は数量・日程を示す見本として金額欄を省いた。 |
| 選択の引継ぎ | 既存の選択セットをサーバー連携メール画面でも使い、件数と製品情報を表示する。一覧から書類作成を直接開けるようにした。 |
| デモ操作ガイド | 日英の5ステップ。画面移動、選択、下書き保存、添付、模擬保存の結果を反映する。非表示・再表示に対応し、リセットで最初の状態に戻る。 |

## 再利用した機能と今回の修正

16人の名前・会社・メールアドレスと写真、書類の生成APIとマッピング、模擬メールのアカウント・保存処理、既存のワークスペース分離・CSRF・セッション期限を再利用した。デモ開始直後の不要なサーバーへの書き戻しを省いた。添付サイズをH2から取得する際の列名を修正し、デモのリセットと終了時は生成書類をテンプレートの削除より先に片付けるようにした。

## 変更ファイル

- デモデータとセッション — `DemoSessionService.java`、`DemoContactSamples.java`、`WorkspaceMapper.java`
- テンプレートと添付 — `Phase5Service.java`、`DemoDocumentSamples.java`、`DocumentTemplateService.java`、`DocumentMapper.java`
- 画面 — `taskmail.js`、`taskmail-persistence.js`、`taskmail-phase5.js`、`taskmail-documents.js`、`taskmail-phase8.js`、`demo-session.js`
- テスト — `DemoContactsIntegrationTests.java`、`DemoSessionServiceTests.java`
- 文書 — `README.md`、`docs/phase11-demo-guide.md`、`docs/phase11-r2-report.md`

## ブラウザーとAPIの確認

既存のChrome DevTools検証スクリプトを再利用し、ポート18087の専用デモを操作した。

| シナリオ | ブラウザー結果 |
| --- | --- |
| A — メール | 1440pxで2明細を選択し、作成画面への引継ぎと一覧に戻った際の選択維持を確認。仕入先宛の下書きに2商品が入り、UUIDが本文に出ないことを確認した。 |
| B — 書類・添付 | 一覧の書類ボタンから2明細を引き継ぎ、Excelを生成。履歴で下書きに添付し、模擬Gmailに保存した。390pxでもテンプレートを選んでWordを生成した。ブラウザーでダウンロードしたExcelとWordは、保存ファイルを開いて挿入内容を確認した。 |
| C — ガイド・リセット | ガイドが0/5から5/5へ進むこと、言語切替、390pxでの非表示・再表示を確認。リセット後に7明細、8人ずつ2ページの連絡先、ガイド0/5、選択と下書きの初期化を確認した。 |
| D — 回帰 | 390pxと1440pxで受注残一覧のページ全体に横方向のはみ出しがないことを確認。通常ログイン、別ゲスト分離、無操作60分・最大180分の期限はJUnitまたは隔離APIで確認した。 |

隔離したデモ専用H2でAPIを確認した。同一仕入先の2明細を下書き1件にまとめ、異なる仕入先の明細は別々に生成した。報告書と発注書のExcel、倉庫作業指示書のWordをダウンロードして内容を読み取り、発注書付き下書きの模擬Gmail保存、作業指示書付き下書きの模擬Outlook保存を確認した。別ゲストからの受注残取得は拒否され、リセットで書類と下書きが削除され、7明細と16連絡先に戻った。

模擬Outlookの添付付き保存はAPI確認。初見利用者の所要時間は計測していない。テスト用のサーバーとChromeは確認後に停止した。

## JUnit・Mavenパッケージ化

開発DBから隔離した作業コピーで、ルートのExcelテスト用ファイルも含めて全JUnitを実行した。共有Mavenキャッシュのロックを作成できなかったため、キャッシュは削除せず `mvnw.cmd -o -Daether.syncContext.named.factory=noop clean package` を使用した。テストは省略していない。

結果は **52件中49件成功、失敗2件、エラー1件、スキップ0件**。デモ連絡先・テンプレート・リセットの統合テスト5件と、セッションのテスト4件は成功した。MavenはSurefireで停止し、公開用JARのパッケージ化には到達しなかった。

変更前の `5859132` を別の作業コピーで検証し、次の3件が元から再現することを確認した。

- `DatabaseRestartTests.fileDatabaseKeepsTasksAfterApplicationContextRestart` — 再起動後のタスクIDが `restart-task` から `T001` に変わる。
- `DatabaseRestartTests.oldFileSchemaGainsVisibilityWithoutLosingRows` — 旧ID `old-task` で詳細を開くと404になる。
- `SpreadsheetServiceTests.mappingProfilesAndExcelTemplateAreWorkspaceScoped` — 出力の先頭セルに受注番号 `001234` の代わりにタスクID `export-test` が入る。

## Phase 12への引継ぎ

公開用JARの前に、タスクID移行とExcelエクスポートの既存テスト3件を整理し、テスト付きのパッケージ化を通す。今回の3種類はすべて `SAMPLE` 表示付き。実運用で使う書式、印刷レイアウト、既存42サンプルの全組み合わせは個別検証の対象。
