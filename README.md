# TaskMail Assist

貿易・受発注から一般事務まで、タスク、連絡先、メール下書き、Excel/Word書類の作成を一つのワークスペースで管理するWebアプリケーションです。Java、Spring Boot、Thymeleaf、MyBatis、H2 Databaseで動作します。メールは自動送信しません。

TaskMail Assist is a workspace app for tasks, contacts, email drafts, and Excel/Word documents. It uses Java, Spring Boot, Thymeleaf, MyBatis, and H2. Email is not sent automatically.

## 起動方法

Java 17以上とMaven Wrapperを使います。空のDBを初めて起動するときは、14文字以上の初期管理者パスワードを環境変数に設定してください。

```powershell
$env:TASKMAIL_ADMIN_USERNAME='admin'
$env:TASKMAIL_ADMIN_PASSWORD='<14文字以上の安全なパスワード>'
.\mvnw.cmd spring-boot:run
```

ブラウザで <http://localhost:8080/login> を開きます。初回ログインではパスワード変更が必要です。登録後は初期パスワードの環境変数を取り除けます。既存DBは削除せず、起動時に必要なテーブル・列を追加します。変更前にDBをバックアップしてください。

テストとパッケージ作成:

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
```

## 技術構成

- Java 17、Spring Boot 4.0.10、Maven
- Spring MVC、Thymeleaf、MyBatis、H2、Validation、Lombok、DevTools
- CSSとJavaScriptは`src/main/resources/static`、Thymeleaf画面は`src/main/resources/templates`
- Javaの基底パッケージは`com.taskmailassist`。Web層は`web`、業務ロジックは`service`、MyBatisは`mapper`、業務データは`model`
- H2ファイルDBは`./data/taskmailassist`。テストは専用のインメモリDBを使用します。

## 画面と実装状況

- `/`：ダッシュボード、ワークスペース、タスク一覧・カスタム列、Excel/CSV取込、アドレス帳、メール下書き、書類、タイマー、自動化ルール。日本語・英語切替とワークスペース別の外観設定があります。
- `/profile`：本人のログインID・パスワード変更。
- `/admin/users`：管理者によるユーザー、ロール、ワークスペース所有者の管理。
- Spring Securityによるログイン、CSRF保護、ADMIN/MEMBER/VIEWERの権限管理を実装しています。
- Phase 10では共通デザインと操作性を改修中です。PDF生成、メール自動送信、クラウド公開は未実装です。

## 画面例 / Screenshots

架空データの画面例は[docs/screenshots](docs/screenshots)にあります。ログイン、ダッシュボード、タスク、取込、アドレス帳、メール作成、書類、タイマー、自動化、管理画面、スマートフォン、ダークモードを含みます。

The screenshots use fictional data and cover the main workflow, administration, mobile layout, and dark mode.

## 現在の制限 / Current limits

Phase 10-R2/R3は一部完了です。CSV取込からメール下書き保存まで確認しています。Excel/Wordの生成・添付、自動化実行、一般利用者のブラウザー操作などは総合確認が残っています。外部メールの実アカウントでの動作は確認していません。

Phase 10-R2/R3 remains partially verified. Document generation and attachments, automation execution, and browser testing with non-admin users still need review. Live external mail accounts were not used.

詳細は[Phase 9報告](docs/phase9-report.md)、[Phase 10開発記録](docs/phase10-report.md)、[UI設計ガイド](docs/phase10-ui-design-guide.md)を参照してください。元のHTML、企画書、要件定義書、機能仕様書はルートに保持しています。
