# TaskMail Assist

## 日本語

TaskMail Assist は、貿易・SCMの受発注タスク、連絡先、メール下書き、Excel/CSV取込、Purchase OrderやCommercial Invoiceの作成をまとめるJava/Spring Bootの業務支援アプリです。Spring Security、MyBatis、H2 Database、Thymeleafを使用します。

### デモを起動する

Java 17を用意し、Windows PowerShellで実行します。

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

`http://localhost:8080/login` の「デモを体験する」を選ぶか、`http://localhost:8080/demo/start` を直接開きます。アカウント登録は不要です。Try Demoは利用者ごとに専用ユーザーとワークスペースを作り、架空の受発注データを用意します。ログアウトで当該利用者のサーバー側データを削除します。デモセッションは60分の無操作または開始から180分で終了します。

デモ用H2 Databaseは `data/demo/taskmail-demo`、デモ用ファイル領域は `data/demo/files` です。通常環境の `data/taskmailassist` とは分離し、デモ起動前に実効データソースを検査します。Outlook/Gmailは模擬アカウントと下書き保存を使い、外部メールサービスへ接続しません。

サンプルCSVは `samples/phase11-demo-orders.csv`、既存のExcel例は `SAP_Sales_Order_sample.xlsx` です。詳細は [デモ操作ガイド](docs/phase11-demo-guide.md)、[構成図](docs/phase11-demo-architecture.md)、[Phase 11報告](docs/phase11-report.md) を参照してください。

### 通常環境

通常環境は既存のSpring Securityログインを使用します。初回は `TASKMAIL_ADMIN_USERNAME` と14文字以上の `TASKMAIL_ADMIN_PASSWORD` を設定して起動してください。デモ用設定は通常環境に適用されません。

### テスト

```powershell
.\mvnw.cmd clean package
```

## English

TaskMail Assist is a Java/Spring Boot workspace for trade and SCM order tasks, contacts, email drafts, Excel/CSV import, and Purchase Order or Commercial Invoice generation. It uses Spring Security, MyBatis, H2 Database and Thymeleaf.

### Start the demo

Install Java 17, then run:

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Open `http://localhost:8080/login` and choose **Try Demo**, or open `http://localhost:8080/demo/start` directly. No account is required. Each visitor receives a separate guest identity, workspace and fictional order data. Sign out removes that visitor's server-side records. A session expires after 60 minutes of inactivity or 180 minutes total.

The demo H2 database is stored at `data/demo/taskmail-demo`; demo file storage is `data/demo/files`. The regular `data/taskmailassist` database remains separate, and startup fails if the demo profile resolves to a different datasource. Outlook and Gmail use local simulated accounts and draft saves; the demo does not connect to external mail services.

The sample CSV is `samples/phase11-demo-orders.csv`; an existing Excel example is `SAP_Sales_Order_sample.xlsx`. See the [demo guide](docs/phase11-demo-guide.md), [architecture](docs/phase11-demo-architecture.md), and [Phase 11 report](docs/phase11-report.md).

### Regular environment

The regular profile keeps the existing Spring Security login. Set `TASKMAIL_ADMIN_USERNAME` and a `TASKMAIL_ADMIN_PASSWORD` of at least 14 characters for the initial administrator. Demo settings are not applied to the regular profile.

### Tests

```powershell
.\mvnw.cmd clean package
```
