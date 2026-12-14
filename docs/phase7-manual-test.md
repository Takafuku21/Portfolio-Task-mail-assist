# Phase 7 手動テスト手順（API初期版）

## 準備

1. テスト用DBを指定して `.\mvnw.cmd spring-boot:run` を起動し、`http://localhost:8080` を開く。
2. H2 Consoleを使う場合、`application.properties` のJDBC URLを使用する。実データではなく、テスト専用ワークスペースを使用する。
3. Phase 7 UIは未接続のため、以下のAPIはcurl、Postman等から確認する。

## タイマー

1. `POST /api/workspaces/{ws}/phase7/timers` に `{"taskId":"<task-id>","durationSeconds":60}` を送り、READYを確認する。
2. `POST .../timers/{id}/start`、`pause`、`resume`、`stop`、`reset` を試し、`GET .../timers` のstatus/remainingSeconds/dueAtを確認する。
3. 60秒後にnotificationsを確認する。ブラウザーを閉じてもSpring Bootプロセスが稼働中なら通知を作る。
4. 開発用ではない一時DBでタイマーを開始し、Spring Bootを停止・再起動して期限超過後に一度通知されることを確認する。

## リマインダー

1. `POST /reminders` にタイトル、本文、`notifyAt`（ISO LocalDateTime）、任意のtaskIdを指定する。
2. 過去日時を指定すると次の監視周期で通知が作られることを確認する。
3. `PUT /reminders/{id}` で編集、`DELETE` で削除する。
4. `GET /notifications` から `POST /notifications/{id}/acknowledge` を実行し、確認日時が保存されることを確認する。

## 自動化ルール

1. `POST /rules` でtriggerType、config、conditions、actionsを指定する。新規は必ず無効状態。
2. 列名変更後も使える列IDを使い、`/rules/{id}/test` で一致タスクのみが返ることを確認する。
3. NOTIFICATION Actionだけのルールを `/run` で手動実行し、通知と実行履歴を確認する。
4. `/rules/{id}/enabled` で有効化し、指定日時を小さく設定して定期ポーラーを確認する。
5. 不明な列ID、未知operator、実行上限超過、存在しないワークスペースでエラーになることを確認する。
6. 外部メール/LINE送信が発生しないことを確認する。現状のActionはTaskMail Assist内通知またはPhase 5下書きのみ。

## H2 Console

`docs/phase7-report.md` のSQLを実行し、タイマー状態、通知確認、ルール予定時刻、実行結果を確認する。

## 手動確認の限界

ブラウザーにPhase 7画面はまだ接続されていません。データ変更Trigger、差分イベント、書類生成Action、Phase 4 Excel取込後の自動処理、再試行、複数インスタンス排他は未実装です。これらは本手順の合格対象に含めません。
