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

	@Insert("INSERT INTO workspaces (id, name, kind, reference_date) VALUES (#{id}, #{name}, #{kind}, #{referenceDate})")
	int insert(WorkspaceRecord workspace);

	@Update("UPDATE workspaces SET name = #{name}, kind = #{kind}, reference_date = #{referenceDate}, updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
	int update(WorkspaceRecord workspace);

	@Delete("DELETE FROM workspace_columns WHERE workspace_id = #{workspaceId}")
	int deleteColumns(@Param("workspaceId") String workspaceId);

	@Insert("INSERT INTO workspace_columns (workspace_id, column_id, name, data_type, options_json, is_required, position) "
			+ "VALUES (#{workspaceId}, #{column.id}, #{column.name}, #{column.type}, #{column.optionsJson}, #{column.required}, #{column.position})")
	int insertColumn(@Param("workspaceId") String workspaceId, @Param("column") WorkspaceColumn column);

	@Select("SELECT column_id AS id, name, data_type AS type, options_json AS optionsJson, is_required AS required, position "
			+ "FROM workspace_columns WHERE workspace_id = #{workspaceId} ORDER BY position, column_id")
	List<WorkspaceColumn> findColumns(@Param("workspaceId") String workspaceId);
}
