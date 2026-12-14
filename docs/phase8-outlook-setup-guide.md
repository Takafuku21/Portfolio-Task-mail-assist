# TaskMail Assist Outlook連携 初期設定

## Microsoft Entra管理センター

1. Microsoft Entra管理センターへサインイン
2. アプリの登録から新しい登録を作成
3. アカウント種別を個人用Microsoftか職場・学校か必要な範囲で選択
4. Redirect URIに`http://localhost:8080/oauth/outlook/callback`を登録
5. Application (client) IDを控える
6. 証明書とシークレットでクライアントシークレットを作成
7. APIのアクセス許可からMicrosoft Graphの委任された`Mail.ReadWrite`を追加
8. 管理者承認が必要な環境では管理者へ承認を依頼

## ローカル環境変数

PowerShell:

```powershell
$env:MICROSOFT_CLIENT_ID="取得したClient ID"
$env:MICROSOFT_CLIENT_SECRET="取得したClient Secret"
$env:MICROSOFT_TENANT_ID="common"
$env:MICROSOFT_REDIRECT_URI="http://localhost:8080/oauth/outlook/callback"
$env:APP_BASE_URL="http://localhost:8080"
$env:TOKEN_ENCRYPTION_KEY="十分にランダムな長い文字列"
```

実値はGitへ保存しないでください。

## Render等へ公開する場合

アプリの公開HTTPS URLへRedirect URIを変更し、Microsoft Entraへ完全一致で登録します。`APP_BASE_URL`と`MICROSOFT_REDIRECT_URI`も公開URLへ設定します。

## 確認事項

- `Mail.Send`は設定しません
- 下書き作成と添付追加のみを使用します
- トークンはサーバー側のH2へ暗号化保存します
- アプリを停止している間は処理できません
