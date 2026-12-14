# TaskMail Assist Phase 8 開発状況報告

作成日: 2026-12-14

## 完了範囲

今回の実装範囲は Phase 8-AからPhase 8-Cです。

- 外部メール連携の共通Mapper/Service/Controller境界
- Outlook OAuth2 Authorization Code Flow（state、PKCE、委任スコープ）
- Microsoft Graphでの下書き作成
- 3 MB未満の添付ファイルをMicrosoft Graphへ保存
- 添付失敗時の外部下書きID保持と失敗履歴
- Outlook/Gmailアカウント一覧、解除、外部保存履歴
- Outlook/Gmail下書き保存の重複防止マッピング
- デモOutlookアカウントと模擬下書き保存
- 設定画面と保存済み下書き画面からの外部保存確認
- トークンのAES-GCM暗号化と環境変数設定

## 未完了

- 実Microsoft OAuthのブラウザー認証は設定値が必要で、今回の実アカウント試験は未実施
- Gmail OAuth/APIは未実装（Phase 8-D）
- Phase 7自動化Action連携は未実装（Phase 8-E）
- 大容量アップロードセッションは未実装
- 一括保存キャンセル、失敗した下書きのみ再処理は未実装
- 既存外部下書きの更新処理は未実装。利用者編集を上書きしない方針で保存済みを維持します
- Spring Security全体認証はPhase 9へ引継ぎ

## 主要ファイル

- [MailIntegrationMapper.java](../src/main/java/com/taskmailassist/mapper/MailIntegrationMapper.java)
- [MailIntegrationService.java](../src/main/java/com/taskmailassist/service/MailIntegrationService.java)
- [OutlookDraftService.java](../src/main/java/com/taskmailassist/service/OutlookDraftService.java)
- [MailIntegrationController.java](../src/main/java/com/taskmailassist/web/MailIntegrationController.java)
- [OutlookOAuthCallbackController.java](../src/main/java/com/taskmailassist/web/OutlookOAuthCallbackController.java)
- [taskmail-phase8.js](../src/main/resources/static/js/taskmail-phase8.js)
- [schema.sql](../src/main/resources/schema.sql)

Gmailはプレースホルダーとして残し、デモGmail画面は次工程まで無効です。

## API

- `GET /api/workspaces/{workspaceId}/mail-integrations/accounts`
- `POST /api/workspaces/{workspaceId}/mail-integrations/demo/{provider}`
- `DELETE /api/workspaces/{workspaceId}/mail-integrations/accounts/{id}`
- `GET /api/workspaces/{workspaceId}/mail-integrations/outlook/authorize`
- `GET /oauth/outlook/callback`
- `POST /api/workspaces/{workspaceId}/mail-integrations/{provider}/accounts/{accountId}/drafts/{draftId}`
- `GET /api/workspaces/{workspaceId}/mail-integrations/mappings`
- `GET /api/workspaces/{workspaceId}/mail-integrations/histories`

## Outlook保存方式

1. Microsoft OAuthでアクセストークンとリフレッシュトークンを取得
2. Graph `POST /v1.0/me/messages`で下書きを作成
3. 作成した下書きIDへ `POST /v1.0/me/messages/{id}/attachments`で添付
4. 下書きID・添付結果・履歴をH2へ保存
5. 同一下書きID・バージョン・アカウント・添付構成は再保存せず成功済みとして維持

添付は各ファイルおよび合計が3 MB未満の場合のみ通常添付します。To/CC/BCCの改行とメール形式を検査します。`Mail.Send`や送信APIはありません。

## テスト

- JUnit全体: 34件成功、0失敗、0エラー、0スキップ
- 内訳: Phase 1〜7の既存31件とPhase 8追加3件
- 追加テスト: デモOutlook保存、二重保存防止、未設定認証、ワークスペース分離
- 実Microsoft/Googleアカウントでは未検証

## Maven

Windowsの自己起動Javaプロセスはテスト前後で無差別停止していません。追加SDKは導入せず、既存のJava HTTPクライアント相当を使用します。
