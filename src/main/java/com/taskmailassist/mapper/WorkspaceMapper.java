package com.taskmailassist.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.taskmailassist.model.WorkspaceColumn;
import com.taskmailassist.model.WorkspaceRecord;

@Mapper
public interface WorkspaceMapper {
	@Delete("DELETE FROM generated_documents WHERE workspace_id IN (SELECT id FROM workspaces WHERE owner_user_id=#{userId})")
	int deleteOwnedGeneratedDocuments(String userId);

	@Select("SELECT id, name, kind, reference_date AS referenceDate FROM workspaces WHERE id = #{id}")
	WorkspaceRecord findById(@Param("id") String id);

	@Select("SELECT id, name, kind, reference_date AS referenceDate FROM workspaces ORDER BY created_at, id")
	List<WorkspaceRecord> findAll();

	@Select("SELECT id, name, kind, reference_date AS referenceDate FROM workspaces WHERE owner_user_id=#{ownerUserId} ORDER BY created_at,id")
	List<WorkspaceRecord> findOwned(@Param("ownerUserId") String ownerUserId);

	@Insert("INSERT INTO workspaces (id, name, kind, reference_date, owner_user_id) VALUES (#{workspace.id}, #{workspace.name}, #{workspace.kind}, #{workspace.referenceDate}, #{ownerUserId})")
	int insert(@Param("workspace") WorkspaceRecord workspace, @Param("ownerUserId") String ownerUserId);

	@Update("UPDATE workspaces SET name = #{name}, kind = #{kind}, reference_date = #{referenceDate}, updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
	int update(WorkspaceRecord workspace);

	@Delete("DELETE FROM workspace_columns WHERE workspace_id = #{workspaceId}")
	int deleteColumns(@Param("workspaceId") String workspaceId);

	@Insert("INSERT INTO workspace_columns (workspace_id, column_id, name, data_type, options_json, is_required, position, is_visible) "
			+ "VALUES (#{workspaceId}, #{column.id}, #{column.name}, #{column.type}, #{column.optionsJson}, #{column.required}, #{column.position}, #{column.visible})")
	int insertColumn(@Param("workspaceId") String workspaceId, @Param("column") WorkspaceColumn column);

	@Update("UPDATE workspace_columns SET name=#{column.name}, data_type=#{column.type}, options_json=#{column.optionsJson}, is_required=#{column.required}, position=#{column.position}, is_visible=#{column.visible} WHERE workspace_id=#{workspaceId} AND column_id=#{column.id}")
	int updateColumn(@Param("workspaceId") String workspaceId, @Param("column") WorkspaceColumn column);

	@Delete("DELETE FROM workspace_columns WHERE workspace_id=#{workspaceId} AND column_id=#{columnId}")
	int deleteColumn(@Param("workspaceId") String workspaceId, @Param("columnId") String columnId);

	@Delete("DELETE FROM workspaces WHERE id=#{id}")
	int deleteWorkspace(@Param("id") String id);

	@org.apache.ibatis.annotations.Delete("DELETE FROM workspaces WHERE owner_user_id=#{userId}")
	int deleteOwnedWorkspaces(@Param("userId") String userId);

	@Insert("INSERT INTO demo_sessions(id,user_id,workspace_id,started_at,last_activity_at) VALUES(#{id},#{userId},#{workspaceId},#{now},#{now})")
	int createDemoSession(@Param("id") String id, @Param("userId") String userId, @Param("workspaceId") String workspaceId, @Param("now") java.time.LocalDateTime now);

	@Select("SELECT id,user_id AS \"userId\",workspace_id AS \"workspaceId\",started_at AS \"startedAt\",last_activity_at AS \"lastActivityAt\" FROM demo_sessions WHERE id=#{id} AND ended_at IS NULL")
	java.util.Map<String,Object> activeDemoSession(@Param("id") String id);

	@Select("SELECT id,user_id AS \"userId\",workspace_id AS \"workspaceId\",started_at AS \"startedAt\",last_activity_at AS \"lastActivityAt\",ended_at AS \"endedAt\",cleanup_error AS \"cleanupError\" FROM demo_sessions WHERE id=#{id}")
	java.util.Map<String,Object> demoSession(@Param("id") String id);

	@Update("UPDATE demo_sessions SET last_activity_at=#{now} WHERE id=#{id} AND ended_at IS NULL")
	int touchDemoSession(@Param("id") String id, @Param("now") java.time.LocalDateTime now);

	@Select("SELECT id,user_id AS \"userId\",workspace_id AS \"workspaceId\",started_at AS \"startedAt\",last_activity_at AS \"lastActivityAt\" FROM demo_sessions WHERE ended_at IS NULL")
	java.util.List<java.util.Map<String,Object>> activeDemoSessions();

	@Select("SELECT id,user_id AS \"userId\",workspace_id AS \"workspaceId\",started_at AS \"startedAt\",last_activity_at AS \"lastActivityAt\",ended_at AS \"endedAt\",cleanup_error AS \"cleanupError\" FROM demo_sessions WHERE ended_at IS NOT NULL AND cleanup_error IS NOT NULL")
	java.util.List<java.util.Map<String,Object>> demoSessionsNeedingCleanup();

	@Update("UPDATE demo_sessions SET ended_at=#{now},cleanup_error=#{error} WHERE id=#{id}")
	int endDemoSession(@Param("id") String id, @Param("now") java.time.LocalDateTime now, @Param("error") String error);

	@Delete("DELETE FROM demo_sessions WHERE id=#{id}")
	int deleteDemoSession(@Param("id") String id);

	@Select("SELECT column_id AS id, name, data_type AS type, options_json AS optionsJson, is_required AS required, position, is_visible AS visible "
			+ "FROM workspace_columns WHERE workspace_id = #{workspaceId} ORDER BY position, column_id")
	List<WorkspaceColumn> findColumns(@Param("workspaceId") String workspaceId);
}
