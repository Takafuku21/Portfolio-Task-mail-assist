package com.taskmailassist.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.taskmailassist.model.ImportHistory;
import com.taskmailassist.model.ImportMappingProfile;

@Mapper
public interface ImportMapper {
    @Select("SELECT id, name, source_headers_json AS sourceHeadersJson, mapping_json AS mappingJson "
            + "FROM import_mapping_profiles WHERE workspace_id=#{workspaceId} ORDER BY name, id")
    List<ImportMappingProfile> profiles(@Param("workspaceId") String workspaceId);

    @Insert("INSERT INTO import_mapping_profiles(id,workspace_id,name,source_headers_json,mapping_json) "
            + "VALUES(#{id},#{workspaceId},#{name},#{headers},#{mapping})")
    int insertProfile(@Param("id") String id, @Param("workspaceId") String workspaceId,
            @Param("name") String name, @Param("headers") String headers, @Param("mapping") String mapping);

    @Update("UPDATE import_mapping_profiles SET name=#{name},source_headers_json=#{headers},mapping_json=#{mapping}, "
            + "updated_at=CURRENT_TIMESTAMP WHERE id=#{id} AND workspace_id=#{workspaceId}")
    int updateProfile(@Param("id") String id, @Param("workspaceId") String workspaceId,
            @Param("name") String name, @Param("headers") String headers, @Param("mapping") String mapping);

    @Delete("DELETE FROM import_mapping_profiles WHERE id=#{id} AND workspace_id=#{workspaceId}")
    int deleteProfile(@Param("workspaceId") String workspaceId, @Param("id") String id);

    @Insert("INSERT INTO import_histories(id,workspace_id,file_name,import_mode,inserted_count,updated_count, "
            + "unchanged_count,skipped_count,error_count,result) VALUES(#{id},#{workspaceId},#{fileName},#{mode}, "
            + "#{inserted},#{updated},#{unchanged},#{skipped},#{errors},#{result})")
    int insertHistory(@Param("id") String id, @Param("workspaceId") String workspaceId,
            @Param("fileName") String fileName, @Param("mode") String mode, @Param("inserted") int inserted,
            @Param("updated") int updated, @Param("unchanged") int unchanged, @Param("skipped") int skipped,
            @Param("errors") int errors, @Param("result") String result);

    @Select("SELECT id, file_name AS fileName, workspace_id AS workspaceId, CAST(imported_at AS VARCHAR) AS importedAt, "
            + "import_mode AS importMode, inserted_count AS insertedCount, updated_count AS updatedCount, "
            + "unchanged_count AS unchangedCount, skipped_count AS skippedCount, error_count AS errorCount, result "
            + "FROM import_histories WHERE workspace_id=#{workspaceId} ORDER BY imported_at DESC, id DESC")
    List<ImportHistory> histories(@Param("workspaceId") String workspaceId);
}
