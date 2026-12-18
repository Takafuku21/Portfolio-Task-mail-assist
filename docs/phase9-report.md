# Phase 9-A～9-C 開発報告

実施日: 2026-12-18  
基準コミット: `1d2eae3`（Phase 8）

## 実装済み機能

- Spring Securityのフォームログイン、ログアウト、CSRF保護を追加しました。ログインIDは `/login` で入力します。未認証のAPI要求は拒否されます。
- BCrypt（cost 12）でパスワードをハッシュ化します。初期パスワード・変更前パスワードのハッシュ値や現在のパスワードはユーザー管理一覧に返しません。
- 初回ログイン時と管理者リセット後にパスワード変更を要求します。本人によるパスワード変更、ログインID変更、管理者による一時パスワード再設定に対応しました。
- 管理者がユーザーを追加し、ログインID・ロール・有効状態を変更できます。一時パスワードは作成・再設定時に一度だけ応答へ含めます。
- ADMIN、MEMBER、VIEWERを導入しました。VIEWERは読み取り専用、ADMINは全ワークスペースを扱え、MEMBERとVIEWERは割り当てられたワークスペースだけを扱います。Service層とHTTP層の双方で確認します。
- 管理者によるワークスペース所有者の割り当て、プロフィール画面、共通ヘッダーのユーザーメニューを追加しました。
- 既存のブラウザー保存データをログインユーザーごとに分離し、サーバー認証・同期の完了前に別ユーザー用のキャッシュを表示しないようにしました。
- 起動時に最初の有効なADMINが存在しない場合は起動を止めます。空のユーザーテーブルへの初回登録は環境変数で行います。
- Phase 7の定期処理は通常設定で無効です。既存のメール連携APIは所有者・書き込み権限を確認します。
- H2 Consoleは通常設定で無効です。`local` プロファイルを明示したローカル開発時のみ有効になります。

## 未実装・今回の対象外

- Phase 5～8の既知の未実装項目、およびPhase 9-D以降。
- Gmail連携の追加開発、PDF生成の追加開発、クラウド公開。
- 複数ユーザーを同一ワークスペースに参加させる共有メンバーシップ。現在はワークスペースごとに所有者を1ユーザー設定します。
- 多要素認証、ログイン試行のレート制限、管理操作監査ログ、パスワード期限・履歴。
- 既存の外部メール連携および自動処理の本番運用適合性の再認定。外部連携は既存実装を維持し、ワークスペースの権限で保護しています。Phase 7スケジューラーは無効のままです。

## 作成・変更ファイル

### 新規作成

- `src/main/java/com/taskmailassist/mapper/UserMapper.java`
- `src/main/java/com/taskmailassist/model/AppUser.java`
- `src/main/java/com/taskmailassist/security/` 以下: `SecurityConfig.java`、`TaskMailPrincipal.java`、`MustChangePasswordFilter.java`
- `src/main/java/com/taskmailassist/service/` 以下: `InitialAdministrator.java`、`UserAccountService.java`、`WorkspaceAccessService.java`
- `src/main/java/com/taskmailassist/web/` 以下: `SecurityModelAdvice.java`、`SecurityPageController.java`、`UserAccountController.java`、`WebConfig.java`、`WorkspaceAccessInterceptor.java`
- `src/main/resources/application-local.properties`
- `src/main/resources/static/js/security-pages.js`、`taskmail-security.js`
- `src/main/resources/templates/login.html`、`profile.html`、`users.html`
- `src/test/java/com/taskmailassist/web/LegacyAuthenticatedMockMvcConfig.java`、`SecurityIntegrationTests.java`
- `src/test/resources/application-test.properties`
- `docs/phase9-report.md`

### 変更

- `pom.xml`（Spring Securityとセキュリティテスト依存関係）
- `.env.example`、`src/main/resources/application.properties`、`src/main/resources/schema.sql`
- 認可確認を行う既存のMapper、Service、Controller、および`index.html`、`taskmail.css`、`taskmail.js`、`taskmail-persistence.js`
- 既存MockMvcテストに認証・CSRFを設定し、DB再起動テストにテスト用認証を追加

既存の削除状態だった `.~lock.SAP_Sales_Order_sample.xlsx#` はこの作業の変更ではありません。

## URLと操作方法

- ログイン: `http://localhost:8080/login`
- プロフィール: `http://localhost:8080/profile`
- ユーザー管理（ADMINのみ）: `http://localhost:8080/admin/users`
- ユーザー管理画面からログインID・ロール・有効状態を更新し、ワークスペースの所有者を選択します。新規ユーザー追加とパスワード再設定では一時パスワードがその応答時だけ表示され、利用者は次回ログインで変更します。
- 本人はプロフィールからログインIDまたはパスワードを変更します。ログインID変更後はセッションを終了し、再ログインを求めます。

## 初期管理者

初めて空のユーザーテーブルで起動するときだけ、秘密管理サービスまたはローカルの未追跡環境設定で次を指定します。

```text
TASKMAIL_ADMIN_USERNAME=<初期管理者のログインID>
TASKMAIL_ADMIN_PASSWORD=<14文字以上の初期パスワード>
```

アプリケーションはパスワードをBCrypt化して保存し、初回ログインで変更を要求します。登録後は初期パスワード環境変数を取り除けます。既にユーザーがあるDBでは環境変数から管理者を追加しません。最終の有効なADMINを無効化または別ロールへ変更する要求は拒否します。

## DB設計・既存データ移行

- `app_users`を追加し、ログインID、一方向ハッシュ、ロール、有効状態、初回変更フラグを保持します。
- 既存`workspaces`へ nullableな`owner_user_id`とユーザー参照制約・索引を追加しました。既存ワークスペースや配下データを削除しません。
- 起動時、まだ所有者のない既存ワークスペースを最初の有効ADMINへ割り当てます。以後、管理者画面から別の有効ユーザーへ再割り当てできます。
- 起動SQLは`CREATE IF NOT EXISTS`と`ADD COLUMN IF NOT EXISTS`を使う加算的変更です。移行前のDB複製・バックアップと、所有者割当後の確認は運用手順として必要です。
- テストは開発用ファイルDBを使わず、`application-test.properties`の専用インメモリH2を使います。DB再起動テストは各テスト専用の一時ファイルDBを使います。

## テスト・パッケージ

2026-12-18に`.\mvnw.cmd test -q`と`.\mvnw.cmd package -q`を実行しました。既存34件とセキュリティ統合テスト3件を含む計37件で、成功37、失敗0、エラー0、スキップ0です。Mavenパッケージ化も成功し、`target/taskmail-assist-0.0.1-SNAPSHOT.jar`を生成しました。

確認したケース: 正常・誤パスワードログイン、匿名API拒否、CSRF欠落拒否、初回パスワード変更フラグ、ユーザー作成・無効化、最終ADMIN保護、VIEWERの更新拒否、所有者外ワークスペース拒否、Service層の書き込み拒否、DB再起動後の既存データ保持。

## 残存するセキュリティ上の課題

- ログイン試行のレート制限、多要素認証、監査ログは未実装です。運用環境ではTLS終端、セッションCookieのSecure設定、秘密情報保管・ローテーションも別途構成してください。
- 所有者は1ユーザーのみです。共同利用が必要なら、所有者列だけでなくロール別のワークスペースメンバーシップ設計が必要です。
- 既存のPhase 5～8の全操作経路について継続的な認可レビューが必要です。新しいController/Serviceや非同期処理を追加するときは同等のworkspace権限を適用してください。
- `local`プロファイルではH2 Consoleが開きます。共有環境や本番環境でこのプロファイルを有効にしないでください。
- `application-test.properties`の管理者資格情報はテスト専用です。実環境へ流用しないでください。

## Phase 9-D以降への引継ぎ

1. 共同ワークスペースが必要かを決め、メンバーシップテーブルとロール別権限を設計する。
2. 認証試行制限、管理操作監査ログ、TLS・セッションCookie、秘密情報ローテーションを運用要件に合わせて整備する。
3. Phase 5～8の各API、添付・生成書類、OAuthトークン、定期処理について権限境界を継続監査し、非同期処理に実行ユーザー／所有者の境界を明示する。
4. 既存DBのバックアップ、初回ADMIN環境変数の設定、既存ワークスペース所有者の割当結果をローカルおよび配布環境で確認する。
5. 以降の開発では専用テストDBを使い、管理者・一般利用者・閲覧者・別所有者・匿名の回帰テストを追加する。
