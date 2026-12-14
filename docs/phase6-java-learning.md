# Phase 6 Java学習資料

## 画面からJavaまで

`taskmail-documents.js` が画面イベントを受け、`/api/workspaces/{ws}/documents` の `DocumentController` を呼びます。アップロードは `MultipartFile` をControllerで受け取り、`DocumentFiles.read` がサイズ、拡張子、MIME、内容を調べて上限付き `byte[]` にします。画面の「プレビュー」はControllerの `preview`、生成確定は `generate` を呼びます。

## Controller、Service、Mapper、Model

- `DocumentController`: URLとHTTP入出力を担当。JSON/Multipartを受け、ダウンロード用 `ResponseEntity<byte[]>` とContent-Type、ダウンロード名を返します。
- `DocumentTemplateService`: テンプレートの作成、改訂、検査、初期テンプレート一覧を担当。
- `DocumentGenerationService`: 選択タスクの読込み、列ID検査、グループ分け、変数値生成、確認用ハッシュ、履歴保存を担当。
- `ExcelDocumentService`, `WordDocumentService`: POIのExcel/Word構造を扱い、テンプレート本体をbyte配列から読んで別のbyte配列を作ります。
- `DocumentStorageService`: 書類/外部ファイルとメール下書きを関連付け、同一取引先か検証します。
- `DocumentMapper`: MyBatisのSQLでテンプレート、改訂、BLOB、履歴、添付を読み書きします。
- `DocumentSpec`: テンプレート設定、セル/トークンのBinding、金額設定、生成Requestを表すrecord DTOです。ブラウザー入力がModelに変換されます。

## Excelのセル書込み

`ExcelDocumentService.render(byte[], DocumentSpec, List<Map<String,String>>)` は `XSSFWorkbook` を開き、`spec.sheet()` のSheetと、各Bindingのセル番地を `CellReference` で解決します。`detail=true` のセルは複数明細を順に書き、必要な場合は元の明細行の書式をコピーします。数値・日付は指定されたformatに応じて型付きセルとして入れます。式セルの上書きや危険な明細行構造はエラーで中止します。

POIの `Workbook` がファイル、`Sheet` がワークシート、`Row` が行、`Cell` がセルです。Excel書式は `CellStyle` のコピーで維持し、数値表示形式だけ新しいDataFormatにします。

## Word置換

`WordDocumentService.tokens` は `XWPFDocument` から本文、表、ヘッダー、フッターを走査して `{{...}}` を検出します。`render` はParagraph内の全Run文字列を連結して検索し、Run境界を計算して逆順に置換するため、`{{company_` と `name}}` のように分割されたプレースホルダーも置換できます。`XWPFParagraph` が段落、`XWPFRun` が書式を持つ文字列区間です。非標準の複合Runは安全を優先して拒否します。

## List、Map、Stream、宛先グループ

明細は `List<TaskResponse>`、カラム値は `Map<String,String>`、`Map` のキーに内部カラムIDを用います。列の表示名を変えてもIDが同じならマッピングが保たれます。`DocumentGenerationService` は選択タスクを読み、`LinkedHashMap<String,List<TaskResponse>>` にまとめます。キーにはグループ列、宛先列、連絡先型の列を加え、異なる相手のデータを同じ出力に混ぜないようにします。ここはStreamの `Collectors.groupingBy` ではなく、タスクを検査しながら明示的にMapへ入れる実装です。Streamは列ID収集やリスト変換などで利用します。

## 文字列置換と入力安全性

書類変数は固定ルールで `{{name}}` を正規表現検索し、ID/許可済みフィールドの値へ置換します。Java式、JavaScript、テンプレート内コードは実行しません。`Matcher.quoteReplacement` で置換値中の `$` や `\\` を正規表現命令にしないでいます。Excel/Word出力はApache POIのテキストAPIに値を渡し、HTMLとして画面表示する場合はDOMの `textContent` を使います。

## 金額、例外、トランザクション

`DocumentAmounts` は `BigDecimal` で数量×単価、税・合計を算出し、`RoundingMode.valueOf` から指定の丸めを選びます。`double` の二進誤差による金額計算を避けます。通貨列が異なると例外を出し、換算レートを推測しません。

Mapper/POIの処理で例外が起きた場合、Controllerが400/404/409へ変換します。テンプレート改訂、生成書類と添付のDB変更には `@Transactional` を用い、関連レコードのみが残る状態を避けます。ファイル本体も同一H2のBLOBなので、ファイルとDBのコミットが分かれません。

## ファイル、Path、入出力

現実装はローカルのファイル保存ではなくH2のBLOBを使うため、生成ファイルをアプリケーションディレクトリへ書き出す `Path` はありません。`ByteArrayInputStream` / `ByteArrayOutputStream` とtry-with-resourcesで閉じ、UUIDを内部IDにします。アップロードの元ファイル名は厳しく検査し、生成名の禁止文字を置換し、最大長を制限します。DB保存後にダウンロードControllerがMIMEタイプを指定して返します。MIMEは拡張子から決め、`nosniff` と `no-store` を返します。

## 変更する場所

挿入元やテンプレートごとの項目設定は画面/DBの `DocumentSpec.Binding` に保存します。Excelのセル処理は `ExcelDocumentService.render`、Wordの置換は `WordDocumentService.render`、金額式は `DocumentAmounts.calculate`、グループ分けや必須判定は `DocumentGenerationService.build`、拡張子/ZIP/XML検証は `DocumentFiles.read/office` が担当します。
