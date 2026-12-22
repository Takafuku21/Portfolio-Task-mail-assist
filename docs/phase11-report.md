# Phase 11 実装報告

日付：2026-12-22（日本時間）

## 11-A：デモ環境

`demo` Springプロファイル、分離したH2・ファイル保存先、データソース初期化前の接続先検査、個別ゲストユーザー・ワークスペース作成、権限制御を実装しました。サーバー側で無操作期限・最大継続時間を判定し、期限前警告、継続操作、ログアウト時削除、15分間隔の期限切れ削除再試行、手動リセットを追加しました。削除対象は当該ゲストが所有するすべてのワークスペースです。

## 11-B：模擬メール

既存Outlookの `DEMO` プロバイダーを再利用しました。Gmail模擬下書きID、Gmailデモ操作、成功した模擬保存を表示するメールボックスAPIを追加しました。デモ中はOAuth入口を拒否します。実際のメール送信はしていません。デモプロファイルではPhase 7の定期実行を無効にしています。

## 11-C：業務体験

ゲストには架空の注文データ3件を用意し、既存UIの取込・出力、テンプレート、書類生成、下書き、添付機能を利用できる構成にしました。`samples/phase11-demo-orders.csv`、セッション警告、デモリセット操作を追加しました。既存の言語切替に合わせ、Try Demo、警告、リセットを日本語・英語で表示します。

## 11-D：検証

`mvnw.cmd clean package -q` 成功。42テスト、失敗0、エラー0、スキップ0で、`target/taskmail-assist-0.0.1-SNAPSHOT.jar` を生成しました。単体テストでは利用者・ワークスペース分離、無操作期限、最大継続時間、誤ったデータソースを拒否する処理を確認しました。JARのHTTP確認では、直接 `GET /demo/start` からゲスト画面へ遷移し、サンプル注文3件、利用者間分離（HTTP 403）、OAuth拒否（HTTP 403）、Outlook/Gmail模擬保存（HTTP 200）、メールボックス2件、手動リセット、同時デモ開始要求の重複防止を確認しました。`jdbc:h2:mem:regular` への上書きはデータベース初期化前に起動拒否されました。ブラウザー実行環境がなかったため、実画面の操作・表示確認とスクリーンショットは未実施です。

## 起動方法

```powershell
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

ログイン画面は `http://localhost:8080/login`、直接開始URLは `http://localhost:8080/demo/start` です。保存先は `data/demo/taskmail-demo` と `data/demo/files` です。既存Excel例はリポジトリ直下の `SAP_Sales_Order_sample.xlsx`、追加したCSV例は `samples/phase11-demo-orders.csv` です。

## 変更箇所

- `src/main/java` と `src/main/resources`：プロファイル、接続先検査、ゲストのライフサイクル、セキュリティ、メール模擬処理、Mapper、DB定義。
- `samples/phase11-demo-orders.csv`：架空注文CSV。
- READMEとPhase 11のガイド、構成説明、手動確認記録、リリース確認表、本報告。

## 未完了・引継ぎ

- ブラウザーでの取込、書類生成・ダウンロード・添付、模擬保存後の表示、スマートフォン操作を確認する。
- 短縮時間設定で期限切れと定期削除再試行を統合確認する。
- ブラウザー確認後、`docs/screenshots/` にスクリーンショットを保存する。
- Phase 12では、デモ用受信メールの永続レコードとブラウザー自動E2Eテストを追加できます。
