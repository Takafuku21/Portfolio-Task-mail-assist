package com.taskmailassist.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.taskmailassist.model.TaskRecord;

@Mapper
public interface TaskMapper {

	@Select("SELECT task_id AS id, values_json AS valuesJson, searchable_text AS searchableText "
			+ "FROM tasks WHERE workspace_id = #{workspaceId} ORDER BY updated_at DESC, task_id")
	List<TaskRecord> findAll(@Param("workspaceId") String workspaceId);

	@Select("SELECT task_id AS id, values_json AS valuesJson, searchable_text AS searchableText "
			+ "FROM tasks WHERE workspace_id = #{workspaceId} AND task_id = #{taskId}")
	TaskRecord findById(@Param("workspaceId") String workspaceId, @Param("taskId") String taskId);

	@Select("SELECT COUNT(*) FROM tasks WHERE workspace_id = #{workspaceId} AND task_id = #{taskId}")
	int count(@Param("workspaceId") String workspaceId, @Param("taskId") String taskId);

	@Insert("INSERT INTO tasks (workspace_id, task_id, values_json, searchable_text) "
			+ "VALUES (#{workspaceId}, #{task.id}, #{task.valuesJson}, #{task.searchableText})")
	int insert(@Param("workspaceId") String workspaceId, @Param("task") TaskRecord task);

	@Update("UPDATE tasks SET values_json = #{task.valuesJson}, searchable_text = #{task.searchableText}, "
			+ "updated_at = CURRENT_TIMESTAMP WHERE workspace_id = #{workspaceId} AND task_id = #{task.id}")
	int update(@Param("workspaceId") String workspaceId, @Param("task") TaskRecord task);

	@Delete("DELETE FROM tasks WHERE workspace_id = #{workspaceId} AND task_id = #{taskId}")
	int delete(@Param("workspaceId") String workspaceId, @Param("taskId") String taskId);
}
