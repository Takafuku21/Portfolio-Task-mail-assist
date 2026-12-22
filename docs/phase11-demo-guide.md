# Phase 11 デモ操作ガイド

## 起動方法

Java 17をインストールし、WindowsのPowerShellでリポジトリ直下から実行します。

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

`http://localhost:8080/login` を開いて「デモを体験する」を押すか、`http://localhost:8080/demo/start` に直接アクセスします。アカウント登録やメールサービスへのログインは不要です。デモ専用H2 Databaseは初回利用時に `data/demo/taskmail-demo` に作成されます。8080番ポートが使われている場合は、`--server.port` で別のポートを指定してください。

`demo`プロファイルを有効にして起動する必要があります。通常プロファイルではデモ機能は無効です。VS Codeなどの起動構成を使う場合も、アクティブプロファイルに `demo` を指定してください。

## 操作の流れ

1. 「タスク」を開き、サンプル受発注を確認します。ステータス変更や注文追加を試せます。
2. 「Excel取込・出力」を開き、[phase11-demo-orders.csv](../samples/phase11-demo-orders.csv) または既存の `SAP_Sales_Order_sample.xlsx` を使います。
3. 「設定」を開き、OutlookとGmailのデモアカウントを作ります。アドレスは `.example.test` ドメインを使用します。
4. メールを作成して下書き保存し、デモアカウントへ模擬保存します。連携画面の「デモメールボックス」で保存結果を確認します。
5. 「書類」を開き、Purchase OrderまたはCommercial Invoiceを生成してダウンロードします。生成済み書類を下書きへ添付できます。
6. ユーザーメニューの「デモをリセット」で初期サンプル状態へ戻せます。「ログアウト」ではその利用者のサーバー側データを削除します。

デモプロファイルはOutlookのOAuth入口を拒否し、外部メール通信をしません。通常プロファイルの既存ログインとデータソース設定はデモ設定から独立しています。

## 設定値

`application-demo.properties` またはSpringの設定で以下を変更できます。

| 設定項目 | 既定値 |
| --- | --- |
| `taskmail.demo.idle-timeout`（無操作期限） | `PT60M` |
| `taskmail.demo.max-duration`（最大継続時間） | `PT180M` |
| `taskmail.demo.warning-before`（警告までの時間） | `PT5M` |
| `taskmail.demo.cleanup-interval`（期限切れ削除間隔） | `PT15M` |
| `taskmail.demo.storage-root`（デモファイル保存先） | `./data/demo/files` |

データソースURLは誤接続防止のため検査され、デモ専用H2パス以外には変更できません。
