# Phase 7 自動化ルール設定ガイド（API初期版）

現在、Phase 7 APIは実装されていますが既存HTML画面とは未接続です。以下はPostman等での初期確認方法です。すべての日時はISO形式、初期タイムゾーンはAsia/Tokyoです。

## 新規ルール

`POST /api/workspaces/{workspaceId}/phase7/rules` にJSONを送ります。`triggerType` は `ONCE`, `INTERVAL`, `DAILY`, `WEEKLY`, `MONTHLY`, `TASK_EVENT`, `IMPORT_EVENT`, `TIMER_EVENT`, `REMINDER_EVENT` を受け付けます。新規ルールは安全のため無効で保存されます。

定期ルールは次の例のように設定します。

```json
{
  "name":"毎朝の未完了タスク通知",
  "triggerType":"DAILY",
  "config":{"frequency":"DAILY","time":"09:00"},
  "conditions":[{"columnId":"status-column-id","operator":"NE","value":"完了"}],
  "actions":[{"type":"NOTIFICATION","title":"未完了タスク","body":"タスクを確認してください"}]
}
```

時間設定は `ONCE` なら `config.at`、`INTERVAL` なら `intervalSeconds`、`WEEKLY` なら `dayOfWeek`（1=月曜〜7=日曜）と `time`、`MONTHLY` なら `dayOfMonth` と `time` です。間隔は60秒〜30日です。

## 条件

`columnId` は表示名ではなくワークスペース列の不変IDを指定します。operatorは `EQ`, `NE`, `GT`, `GTE`, `LT`, `LTE`, `CONTAINS`, `NOT_CONTAINS`, `EMPTY`, `NOT_EMPTY`, `OVERDUE`, `CHANGED` です。条件配列の各要素は `join` に `AND` または `OR` を指定できます。

## Action

- `NOTIFICATION`: アプリ内通知を生成。
- `EMAIL_DRAFT`: Phase 5テンプレートIDと `recipientColumnId` を指定し、TaskMail Assist内にメール下書きを保存。
- `LINE_DRAFT`: Phase 5テンプレートIDと宛先列を指定。外部送信なし。
- `DOCUMENT`: 現在は未対応。登録はできますが実行すると失敗履歴になります。

宛先は連絡先の内部IDが入った列を指定してください。未登録または曖昧な宛先を補完しません。

## テスト・有効化・手動実行

1. `POST /rules/{id}/test` で対象タスクを確認します。このAPIはデータ変更や下書き生成をしません。
2. `POST /rules/{id}/enabled` に `{"enabled":true}` を送って有効化します。
3. `POST /rules/{id}/run` は手動実行し、`GET /executions` で結果を確認します。
4. `GET /notifications` でアプリ内通知を見て、確認後 `POST /notifications/{id}/acknowledge` を実行します。

定期実行はSpring Bootが稼働中のみ実行します。再起動後はDBの `next_run_at` とタイマー `due_at` を再確認します。停止期間中の多数の過去実行を再生するcatch-up方式はなく、期限切れタイマーは一度通知します。業務利用前に手動テスト手順のケースを確認してください。

## サンプル

サンプルルールをDBへ一括登録するUI/APIはまだありません。上記の未完了タスク通知を無効状態のサンプルとして作り、コピーして条件、時刻、Actionを編集できます。
