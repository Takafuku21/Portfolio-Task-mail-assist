# TaskMail Assist Phase 8 Java学習資料

## APIとREST

ControllerはHTTPを受け、Serviceへ処理を委譲し、MapperでDBへ保存します。RESTではリソースごとにGET、POST、DELETEを使い分けます。

- `GET`: 取得
- `POST`: 作成・処理実行
- `DELETE`: 削除

## OAuth2

Authorization Code Flowでは、ブラウザーがMicrosoftの認可画面へ移動し、認可コードがコールバックへ返ります。サーバーがClient Secretとコードをトークンエンドポイントへ送信し、Access TokenとRefresh Tokenを取得します。

stateは認可開始とコールバックの一致を確認し、PKCEのcode_verifier/code_challengeは認可コードの交換を保護します。

## Client ID、Secret、Token

- Client ID: アプリを識別する公開情報
- Client Secret: サーバーだけが保持する機密情報
- Access Token: 外部APIへの短期アクセス権
- Refresh Token: 新しいAccess Tokenへ更新する権限

## 主要クラス

- `OutlookOAuthCallbackController`: OAuthコールバック
- `OutlookDraftService`: Microsoft Graphの認証・下書き・添付
- `MailIntegrationService`: アカウント、重複、履歴、添付とService分離
- `MailIntegrationMapper`: H2との読み書き
- `MailProvider`: Outlook/Gmail拡張の共通境界
- `MailIntegrationController`: REST API

## トークン暗号化

`OutlookDraftService`はAES-GCMでトークンを暗号化し、ランダムnonceを保存します。鍵は`TOKEN_ENCRYPTION_KEY`でサーバー環境から読みます。

## MIMEと添付

MIMEは件名、宛先、本文、添付を一つのメール形式にまとめる規格です。Graphでは本文はJSONの`body`、添付は個別の`fileAttachment`として送信します。

Base64はバイナリを文字列へ変換します。GmailではBase64URLを使うため、`+`と`/`を`-`と`_`へ置換し、末尾の`=`を省略します。

## テスト

`@SpringBootTest`とMockMvcでHTTPをテストし、`MockMvc`がControllerからDBまでをH2テスト環境で実行します。外部APIはデモProviderまたはモックで代替し、実アカウントを利用しません。
