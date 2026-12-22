# Phase 11 デモ操作ガイド

## 起動方法

Java 17を使い、Windows PowerShellでリポジトリ直下から実行します。

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

`http://localhost:8080/login` の「デモを体験する」を押すか、`http://localhost:8080/demo/start` を開きます。アカウント登録やメールサービスへのログインは不要です。デモ機能を使うには `demo` プロファイルが必要です。通常プロファイルでは開始画面のデモボタンも専用エンドポイントも有効になりません。

デモ開始後は画面上部にDEMO MODEと残り時間が表示されます。デモには架空のサンプル注文3件と連絡先16件が含まれます。ブラウザーを再読み込みしても同じゲストのデータを使います。

## 操作の流れ

1. 「タスク」でサンプル受発注、状態変更、新規注文を確認します。
2. 「Excel取込・出力」で [サンプルCSV](../samples/phase11-demo-orders.csv) または `SAP_Sales_Order_sample.xlsx` を選択します。解析後に列を対応付け、差分を確認してから取込を実行します。
3. 「設定」でOutlookとGmailのデモアカウントを作成します。アドレスには `.example.test` を使用します。
4. メールを作成して下書き保存し、模擬アカウントに保存します。連携画面のデモメールボックスで結果を確認します。実メールは送信されません。
5. 「書類」でPurchase OrderまたはCommercial Invoiceを作成します。生成書類はメール下書きに添付できます。
6. 「デモをリセット」で現在のゲストを初期サンプル状態に戻します。開始時刻は延長されません。「ログアウト」または期限切れでは、そのゲストが所有するデータをサーバーから削除します。

デモ中はOAuth入口を拒否します。定期メール自動処理も無効です。通常プロファイルのログインとデータベースはデモ環境から分離されています。

## 期限の設定

`application-demo.properties` またはSpring設定から次の値を変更できます。

| 設定項目 | 既定値 |
| --- | --- |
| `taskmail.demo.idle-timeout`（無操作期限） | `PT60M` |
| `taskmail.demo.max-duration`（最大継続時間） | `PT180M` |
| `taskmail.demo.warning-before`（警告までの時間） | `PT5M` |
| `taskmail.demo.cleanup-interval`（期限切れ削除の再試行間隔） | `PT15M` |
| `taskmail.demo.storage-root`（デモファイル保存先） | `./data/demo/files` |

デモH2接続先は誤接続を防ぐため検査され、デモ専用のファイルH2以外は許可されません。

## R1で確認した画面

[画面画像一覧](screenshots/phase11-r1-dashboard.png)：[ログイン](screenshots/phase11-r1-login.png)、[注文](screenshots/phase11-r1-orders.png)、[連絡先](screenshots/phase11-r1-contacts.png)、[メール](screenshots/phase11-r1-email.png)、[書類](screenshots/phase11-r1-documents.png)、[自動化](screenshots/phase11-r1-automation.png)、[期限警告](screenshots/phase11-r1-demo-warning.png)、[狭い画面](screenshots/phase11-r1-mobile.png)。CSV取込画面は [こちら](screenshots/phase11-r1-import.png) です。
