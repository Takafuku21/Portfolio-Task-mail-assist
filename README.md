# TaskMail Assist

貿易・受発注から一般事務まで、タスク、連絡先、メール下書き、Excel/Word書類の作成を一つのワークスペースで管理するWebアプリケーションです。Java、Spring Boot、Thymeleaf、MyBatis、H2 Databaseで動作します。メールは自動送信しません。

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

詳細は[Phase 9報告](docs/phase9-report.md)、[Phase 10開発記録](docs/phase10-report.md)、[UI設計ガイド](docs/phase10-ui-design-guide.md)を参照してください。元のHTML、企画書、要件定義書、機能仕様書はルートに保持しています。
