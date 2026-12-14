# TaskMail Assist Gmail連携 初期設定

Phase 8-DではまだGmail OAuth/APIを実装していません。以下は次工程の設定準備です。

## Google Cloud Console

1. プロジェクトを作成
2. Gmail APIを有効化
3. OAuth同意画面を設定
4. テストユーザーへ利用者のGoogleアカウントを登録
5. OAuthクライアントID（Webアプリケーション）を作成
6. Redirect URIに`http://localhost:8080/oauth/gmail/callback`を登録
7. 通常は最小権限の`gmail.compose`を検討

## テストモード

Googleのテストモードではリフレッシュトークンに有効期限がある場合があります。送信権限を含む`gmail.compose`は送信APIを実装しない運用でも審査・同意の対象になるため、公開前に公式審査要件を確認します。

公開環境では同意画面、本番テストユーザー、審査、HTTPS、secret管理をPhase 9と合わせて確認します。
