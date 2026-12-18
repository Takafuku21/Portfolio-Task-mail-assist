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

	@Select("SELECT column_id AS id, name, data_type AS type, options_json AS optionsJson, is_required AS required, position, is_visible AS visible "
			+ "FROM workspace_columns WHERE workspace_id = #{workspaceId} ORDER BY position, column_id")
	List<WorkspaceColumn> findColumns(@Param("workspaceId") String workspaceId);
}
