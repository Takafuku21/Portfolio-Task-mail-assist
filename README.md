# TaskMail Assist

貿易・受発注業務で使うタスク管理とメール下書き作成を支援するWebアプリケーションです。既存のv2.8画面をSpring BootとThymeleafで表示し、ワークスペースとタスクをH2 Databaseへ保存します。画面は架空データ専用で、メールを自動送信しません。

## 起動方法

Java 17とMaven Wrapperを使います。

```powershell
.\mvnw.cmd spring-boot:run
```

ブラウザで <http://localhost:8080/> を開きます。Renderなどの環境では`PORT`環境変数を使用します。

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
- H2ファイルDBは`./data/taskmailassist`。起動時に既存LocalStorageからワークスペース・列・タスクを不足分のみ取り込みます。

## 現在の範囲

- `/`でv2.8画面を表示
- 日本語・英語切替や画面内の操作は既存JavaScriptを利用
- CSS/JavaScriptをSpring Bootの静的リソースとして配信
- ワークスペース単位のタスクCRUDと検索はH2/MyBatis APIへ接続済み。連絡先、テンプレート、履歴、ルール、外観などはLocalStorageに残ります。
- Excel取込、認証、外部メール連携は未実装

DB設計は[database-design.md](docs/database-design.md)、開発計画は[development-plan.md](docs/development-plan.md)を参照してください。元のHTML、企画書、要件定義書、機能仕様書はルートに保持しています。
