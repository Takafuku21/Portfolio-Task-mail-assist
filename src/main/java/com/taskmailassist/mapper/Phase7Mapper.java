package com.taskmailassist.mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface Phase7Mapper {
    @Select("SELECT id,workspace_id AS workspaceId,task_id AS taskId,duration_seconds AS durationSeconds,remaining_seconds AS remainingSeconds,status,started_at AS startedAt,due_at AS dueAt,completed_at AS completedAt,action_json AS actionJson,created_at AS createdAt,updated_at AS updatedAt FROM timers WHERE workspace_id=#{ws} ORDER BY created_at DESC") List<Map<String,Object>> timers(String ws);
    @Select("SELECT id,workspace_id AS workspaceId,task_id AS taskId,duration_seconds AS durationSeconds,remaining_seconds AS remainingSeconds,status,started_at AS startedAt,due_at AS dueAt,completed_at AS completedAt,action_json AS actionJson FROM timers WHERE status IN ('RUNNING','PAUSED') AND due_at<=#{now}") List<Map<String,Object>> dueTimers(LocalDateTime now);
    @Insert("INSERT INTO timers(id,workspace_id,task_id,duration_seconds,remaining_seconds,status,started_at,due_at,action_json) VALUES(#{id},#{ws},#{taskId},#{duration},#{remaining},#{status},#{startedAt},#{dueAt},#{action})") int addTimer(Map<String,Object> p);
    @Update("UPDATE timers SET remaining_seconds=#{remaining},status=#{status},started_at=#{startedAt},due_at=#{dueAt},completed_at=#{completedAt},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int updateTimer(Map<String,Object> p);
    @Delete("DELETE FROM timers WHERE workspace_id=#{ws} AND id=#{id}") int deleteTimer(@Param("ws")String ws,@Param("id")String id);
    @Select("SELECT COUNT(*) FROM timers WHERE workspace_id=#{ws} AND id=#{id}") int hasTimer(@Param("ws")String ws,@Param("id")String id);

    @Select("SELECT id,workspace_id AS workspaceId,task_id AS taskId,title,body,notify_at AS notifyAt,enabled,notified_at AS notifiedAt,acknowledged_at AS acknowledgedAt FROM reminders WHERE workspace_id=#{ws} ORDER BY notify_at") List<Map<String,Object>> reminders(String ws);
    @Select("SELECT id,workspace_id AS workspaceId,task_id AS taskId,title,body,notify_at AS notifyAt FROM reminders WHERE enabled=TRUE AND notified_at IS NULL AND notify_at<=#{now}") List<Map<String,Object>> dueReminders(LocalDateTime now);
    @Insert("INSERT INTO reminders(id,workspace_id,task_id,title,body,notify_at,enabled) VALUES(#{id},#{ws},#{taskId},#{title},#{body},#{notifyAt},#{enabled})") int addReminder(Map<String,Object> p);
    @Update("UPDATE reminders SET task_id=#{taskId},title=#{title},body=#{body},notify_at=#{notifyAt},enabled=#{enabled},notified_at=NULL,acknowledged_at=NULL WHERE workspace_id=#{ws} AND id=#{id}") int updateReminder(Map<String,Object> p);
    @Update("UPDATE reminders SET notified_at=#{now} WHERE workspace_id=#{ws} AND id=#{id} AND notified_at IS NULL") int markReminderNotified(Map<String,Object> p);
    @Update("UPDATE reminders SET acknowledged_at=#{now} WHERE workspace_id=#{ws} AND id=#{id}") int acknowledgeReminder(@Param("ws")String ws,@Param("id")String id,@Param("now")LocalDateTime now);
    @Delete("DELETE FROM reminders WHERE workspace_id=#{ws} AND id=#{id}") int deleteReminder(@Param("ws")String ws,@Param("id")String id);

    @Select("SELECT id,workspace_id AS workspaceId,name,trigger_type AS triggerType,config_json AS configJson,conditions_json AS conditionsJson,actions_json AS actionsJson,enabled,next_run_at AS nextRunAt,created_at AS createdAt,updated_at AS updatedAt FROM automation_rules WHERE workspace_id=#{ws} ORDER BY created_at DESC") List<Map<String,Object>> rules(String ws);
    @Select("SELECT id,workspace_id AS workspaceId,name,trigger_type AS triggerType,config_json AS configJson,conditions_json AS conditionsJson,actions_json AS actionsJson,enabled,next_run_at AS nextRunAt FROM automation_rules WHERE enabled=TRUE AND next_run_at<=#{now}") List<Map<String,Object>> dueRules(LocalDateTime now);
    @Insert("INSERT INTO automation_rules(id,workspace_id,name,trigger_type,config_json,conditions_json,actions_json,enabled,next_run_at) VALUES(#{id},#{ws},#{name},#{trigger},#{config},#{conditions},#{actions},#{enabled},#{nextRun})") int addRule(Map<String,Object> p);
    @Update("UPDATE automation_rules SET name=#{name},trigger_type=#{trigger},config_json=#{config},conditions_json=#{conditions},actions_json=#{actions},enabled=#{enabled},next_run_at=#{nextRun},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int updateRule(Map<String,Object> p);
    @Update("UPDATE automation_rules SET enabled=#{enabled},next_run_at=#{nextRun},updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id}") int setRuleEnabled(Map<String,Object> p);
    @Delete("DELETE FROM automation_rules WHERE workspace_id=#{ws} AND id=#{id}") int deleteRule(@Param("ws")String ws,@Param("id")String id);

    @Insert("INSERT INTO notifications(id,workspace_id,source_type,source_id,title,body) VALUES(#{id},#{ws},#{sourceType},#{sourceId},#{title},#{body})") int addNotification(Map<String,Object> p);
    @Select("SELECT id,workspace_id AS workspaceId,source_type AS sourceType,source_id AS sourceId,title,body,created_at AS createdAt,acknowledged_at AS acknowledgedAt FROM notifications WHERE workspace_id=#{ws} ORDER BY created_at DESC") List<Map<String,Object>> notifications(String ws);
    @Update("UPDATE notifications SET acknowledged_at=#{now} WHERE workspace_id=#{ws} AND id=#{id}") int acknowledgeNotification(@Param("ws")String ws,@Param("id")String id,@Param("now")LocalDateTime now);
    @Select("SELECT COUNT(*) FROM notifications WHERE workspace_id=#{ws} AND acknowledged_at IS NULL") int unacknowledgedCount(String ws);
    @Insert("INSERT INTO automation_executions(id,rule_id,workspace_id,trigger_type,scheduled_at,started_at,finished_at,status,dedupe_key,target_count,draft_count,document_count,retry_count,error_reason) VALUES(#{id},#{ruleId},#{ws},#{trigger},#{scheduledAt},#{startedAt},#{finishedAt},#{status},#{dedupe},#{targets},#{drafts},#{documents},#{retries},#{error})") int addExecution(Map<String,Object> p);
    @Update("UPDATE automation_executions SET finished_at=#{finishedAt},status=#{status},target_count=#{targets},draft_count=#{drafts},document_count=#{documents},retry_count=#{retries},error_reason=#{error} WHERE id=#{id} AND workspace_id=#{ws}") int finishExecution(Map<String,Object> p);
    @Select("SELECT id,rule_id AS ruleId,workspace_id AS workspaceId,trigger_type AS triggerType,scheduled_at AS scheduledAt,started_at AS startedAt,finished_at AS finishedAt,status,dedupe_key AS dedupeKey,target_count AS targetCount,draft_count AS draftCount,document_count AS documentCount,retry_count AS retryCount,error_reason AS errorReason FROM automation_executions WHERE workspace_id=#{ws} ORDER BY started_at DESC LIMIT 200") List<Map<String,Object>> executions(String ws);
    @Update("UPDATE timers SET remaining_seconds=0,status='COMPLETED',completed_at=#{now},due_at=NULL,updated_at=CURRENT_TIMESTAMP WHERE workspace_id=#{ws} AND id=#{id} AND status='RUNNING'") int completeTimer(@Param("ws")String ws,@Param("id")String id,@Param("now")LocalDateTime now);
}
