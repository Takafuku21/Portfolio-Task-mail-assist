# TaskMail Assist

## Start regular login and demo together

On Windows, run `.\start-local-and-demo.ps1` from the project folder. It builds the app and starts the regular environment on port 8080 and the isolated demo on port 8081. Open `http://localhost:8080/login`; the login form is for regular use and **Try Demo** opens the demo on port 8081. Both servers must be running for both choices to work.

## 日本語

TaskMail Assistは、貿易・SCMの受発注タスク、連絡先、メール下書き、Excel/CSV取込、Purchase OrderやCommercial Invoiceの作成をまとめるJava/Spring Bootアプリです。Spring Security、MyBatis、H2 Database、Thymeleafを使っています。

### デモを起動する

Java 17を用意し、Windows PowerShellでリポジトリ直下から実行します。

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

`http://localhost:8080/login` で「デモを体験する」を押すか、`http://localhost:8080/demo/start` を直接開きます。アカウント登録は不要です。利用者ごとにゲストID、ワークスペース、架空注文データを作ります。画面上部にはDEMO MODEと残り時間を表示します。「デモをリセット」で開始時のサンプル状態へ戻せます。ログアウトまたは期限切れでは、そのゲストのデータを削除します。無操作60分または開始から180分で期限切れになります。

デモ用H2 Databaseは `data/demo/taskmail-demo`、ファイル保存先は `data/demo/files` です。通常環境の `data/taskmailassist` とは分離し、起動時に接続先を検査します。OutlookとGmailはローカル模擬アカウントと下書き保存を使い、外部メールサービスには接続しません。

サンプルCSVは `samples/phase11-demo-orders.csv`、既存Excel例は `SAP_Sales_Order_sample.xlsx` です。詳細は[デモ操作ガイド](docs/phase11-demo-guide.md)、[構成説明](docs/phase11-demo-architecture.md)、[Phase 11実装報告](docs/phase11-report.md)をご覧ください。

新しいデモセッションには、架空の受注残7明細と顔写真付きの担当者16人が入ります。ホームの操作ガイドから、明細選択・書類生成・添付付き下書きの模擬保存を試せます。[Phase 11-R2の検証結果](docs/phase11-r2-report.md)。
[担当者と画像・受注の対応、確認結果](docs/demo-contact-samples.md) · [アドレス帳の画面（8人ずつ表示）](docs/screenshots/demo-contacts-playful-names.png)。

### Phase 11-R1の画面

[ログイン（日本語）](docs/screenshots/login-citrus-desktop-ja.png) · [ログイン（English）](docs/screenshots/login-citrus-desktop-en.png) · [ログイン（モバイル）](docs/screenshots/login-citrus-mobile.png) · [ダッシュボード](docs/screenshots/phase11-r1-dashboard.png) · [注文](docs/screenshots/phase11-r1-orders.png) · [連絡先](docs/screenshots/phase11-r1-contacts.png) · [メール](docs/screenshots/phase11-r1-email.png) · [書類](docs/screenshots/phase11-r1-documents.png) · [自動化](docs/screenshots/phase11-r1-automation.png) · [期限警告](docs/screenshots/phase11-r1-demo-warning.png)

### 通常環境

通常プロファイルは既存のSpring Securityログインを使います。初期管理者を設定するには `TASKMAIL_ADMIN_USERNAME` と、14文字以上の `TASKMAIL_ADMIN_PASSWORD` を指定してください。デモ設定は通常プロファイルに適用されません。

通常ログインとデモ体験を同じログイン画面から利用する場合は、以下をそれぞれ別のターミナルで起動します。

```powershell
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --server.port=8080
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo --server.port=8081
```

`http://localhost:8080/login` で通常ログイン、または「デモを体験する」を選択できます。デモは8081の既存の開始処理へ接続します。通常DBとデモDB、セッションCookieを分離しています。デモを別のURLで起動する場合は、通常環境の `TASKMAIL_DEMO_START_URL` にその `/demo/start` URLを指定してください。

### テスト

```powershell
.\mvnw.cmd clean package
```

Phase 11-R1の隔離ビルドではJUnit 45件、失敗0、エラー0、スキップ0を確認しました。生成物と手動確認の範囲は[リリース確認表](docs/phase11-release-checklist.md)に記載しています。

## English

TaskMail Assist is a Java/Spring Boot workspace for trade and SCM order tasks, contacts, email drafts, Excel/CSV import, and Purchase Order or Commercial Invoice generation. It uses Spring Security, MyBatis, H2 Database, and Thymeleaf.

### Start the demo

Install Java 17, then run:

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Open `http://localhost:8080/login` and choose **Try Demo**, or open `http://localhost:8080/demo/start` directly. No account is required. Each visitor gets a guest identity, workspace, and fictional order data. The header shows DEMO MODE and the remaining time. **Reset Demo** restores the initial sample state. Sign out or expiry removes that guest's records. A session expires after 60 minutes of inactivity or 180 minutes total.

The demo H2 database is stored at `data/demo/taskmail-demo`; demo files go to `data/demo/files`. It is separate from the regular `data/taskmailassist` database, and startup checks the effective datasource URL. Outlook and Gmail use local simulated accounts and draft saves. The demo does not connect to external mail services.

The demo walkthrough starts with seven order lines and covers document generation, attachment, and saving to a demo mailbox. See the [Phase 11-R2 verification report](docs/phase11-r2-report.md).

The sample CSV is `samples/phase11-demo-orders.csv`; an existing Excel example is `SAP_Sales_Order_sample.xlsx`. See the [demo guide](docs/phase11-demo-guide.md), [architecture](docs/phase11-demo-architecture.md), and [Phase 11 report](docs/phase11-report.md).

### Phase 11-R1 screenshots

[Login (Japanese)](docs/screenshots/login-citrus-desktop-ja.png) · [Login (English)](docs/screenshots/login-citrus-desktop-en.png) · [Login (mobile)](docs/screenshots/login-citrus-mobile.png) · [Dashboard](docs/screenshots/phase11-r1-dashboard.png) · [Orders](docs/screenshots/phase11-r1-orders.png) · [Contacts](docs/screenshots/phase11-r1-contacts.png) · [Email](docs/screenshots/phase11-r1-email.png) · [Documents](docs/screenshots/phase11-r1-documents.png) · [Automation](docs/screenshots/phase11-r1-automation.png) · [Session warning](docs/screenshots/phase11-r1-demo-warning.png)

### Regular environment

The regular profile keeps the existing Spring Security login. Set `TASKMAIL_ADMIN_USERNAME` and a `TASKMAIL_ADMIN_PASSWORD` of at least 14 characters for the initial administrator. Demo settings do not apply to the regular profile.

### Tests

```powershell
.\mvnw.cmd clean package
```

The isolated Phase 11-R1 build completed with 45 JUnit tests, 0 failures, 0 errors, and 0 skipped tests. See the [release checklist](docs/phase11-release-checklist.md) for verified and outstanding items.
