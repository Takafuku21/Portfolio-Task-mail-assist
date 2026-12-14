# Phase 7 Java学習ノート

## 処理の入口を追う

アプリ起動時に `TaskMailAssistApplication` の `@EnableScheduling` がSpring Schedulingを有効化します。`Phase7Service.poll()` が `@Scheduled(fixedDelayString="${taskmail.phase7.poll-ms:5000}")` により前回処理後5秒ごとに動き、H2から期限到達タイマー、リマインダー、ルールを読みます。ControllerはHTTP入力をServiceへ渡し、MapperがSQLを実行します。

```text
ブラウザー/API → Phase7Controller → Phase7Service → Phase7Mapper → H2
                                         │
                                         ├─ Phase5Service.generate / saveDraft
                                         └─ notifications / automation_executions
```

メール下書きは `Phase7Service.executeRule()` が条件一致タスクを絞り、Actionの `EMAIL_DRAFT` / `LINE_DRAFT` から既存 `Phase5Service.generate()` と `saveDraft()` を呼びます。外部送信の呼出しはありません。Phase 6 `DocumentGenerationService.build()` はまだ接続されていません。

## 定期実行と日時

- `@EnableScheduling` はSpringの定期実行を有効にするアプリ設定です。
- `@Scheduled` は対象メソッドを固定間隔またはcronで呼び出す指定です。今回、タイマー/リマインダーのデータを5秒ごとに確認します。
- `TaskScheduler` は実行時刻に合わせた個別タスクを登録する仕組みです。今回は永続ルールがDB更新されるため、再起動後にも設定を読み直せる単純なポーリング方式を選びました。
- `LocalDateTime` は壁時計の日時で、タイムゾーン情報を保持しません。今回のDB日時はAsia/Tokyoの業務時刻として保存します。
- `ZonedDateTime` は日時と `ZoneId` を持ち、タイムゾーン変換や夏時間を扱えます。外部時刻との変換が必要な境界で用います。
- `Duration` は2つの日時の経過時間を秒などで計算します。一時停止時の残秒計算に使います。
- `Clock` は現在時刻の供給元を表します。`Clock.fixed()` に差し替えると、日付依存ロジックを実時間を待たずにテストできます。

## 条件とコレクション

`Phase7Service.condition()` は `switch` でallow-listされたoperatorを判定します。`if` は入力検証や状態遷移など二択の分岐に使います。複数条件の `join` が `AND` の場合はすべて一致、`OR` はどれか一致として選択します。

タスク一覧はJavaの `List<TaskResponse>` です。`Stream` と `filter` はコレクションを条件で絞る標準APIです。現在のタスク抽出は条件配列をループして評価しています。任意コードを式として実行せず、演算子をEnum相当の文字列allow-listに閉じています。専用Enumへの整理は後続改善です。

## DB、トランザクション、排他、重複

`@Transactional` はService処理に使うDB更新を一つのトランザクションにまとめます。複数の定期処理が同じタイマーを完了にしようとしたとき、`UPDATE ... WHERE status='RUNNING'` が最初の一回だけ成功します。通知テーブルの一意制約が同じ元イベントの通知二重作成を防ぎます。スケジュール実行にはworkspaceとルールID、予定日時から作る一意キーを保存します。

現状は単一JVMでの制御です。複数Spring Bootインスタンス間の分散ロック、異常終了したRUNNING履歴の回収、失敗再試行は未実装です。

`try/catch` はAction処理の失敗を捕捉し、本文をログへ出さず履歴のerror_reasonへ短い理由を保存するために使います。例外を一つのルールに閉じ込め、ポーラー全体を止めない設計ですが、再試行は今後追加が必要です。

## Controller / Service / Mapper

- `Phase7Controller`: URL、HTTPメソッド、JSON入力を受け取る。条件判定やSQLは持たない。
- `Phase7Service`: 入力検証、状態遷移、条件評価、定期実行、Action制御を行う。
- `Phase7Mapper`: H2/MyBatis SQLを定義する。
- Model/API入力: 現在はAPI JSONをMapとして扱います。機能拡張時に型安全なRequest recordへの置換を推奨します。

### 読む順序

1. `TaskMailAssistApplication` の `@EnableScheduling`。
2. `Phase7Service.poll()` のタイマー・通知・ルール取得。
3. `Phase7Mapper.dueTimers()` と `dueReminders()` のSQL。
4. `Phase7Service.executeRule()` → `select()` → `condition()` の対象抽出。
5. `Phase5Service.generate()` / `saveDraft()` のメール下書き連携。
6. `automation_executions` への開始記録と成功/失敗更新。

Phase 7の完成前に、Phase 6書類Service、変更イベント、UI、Clock固定のサービステストを追加してください。
