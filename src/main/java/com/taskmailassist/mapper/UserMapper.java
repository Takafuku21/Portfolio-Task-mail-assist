package com.taskmailassist.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.taskmailassist.model.AppUser;

@Mapper
public interface UserMapper {
	@Select("SELECT id, login_id AS \"loginId\", password_hash AS \"passwordHash\", role, enabled, must_change_password AS \"mustChangePassword\" FROM app_users WHERE login_id=#{loginId}")
	AppUser findByLoginId(@Param("loginId") String loginId);

	@Select("SELECT id, login_id AS \"loginId\", password_hash AS \"passwordHash\", role, enabled, must_change_password AS \"mustChangePassword\" FROM app_users WHERE id=#{id}")
	AppUser findById(@Param("id") String id);

	@Select("SELECT id, login_id AS \"loginId\", role, enabled, must_change_password AS \"mustChangePassword\", created_at AS \"createdAt\" FROM app_users ORDER BY login_id")
	List<Map<String,Object>> list();

	@Select("SELECT COUNT(*) FROM app_users")
	int count();

	@Select("SELECT COUNT(*) FROM app_users WHERE role='ADMIN' AND enabled=TRUE")
	int activeAdminCount();

	@Insert("INSERT INTO app_users(id,login_id,password_hash,role,enabled,must_change_password) VALUES(#{id},#{loginId},#{passwordHash},#{role},#{enabled},#{mustChangePassword})")
	int insert(AppUser user);

	@org.apache.ibatis.annotations.Delete("DELETE FROM app_users WHERE id=#{id} AND role='DEMO'")
	int deleteDemoUser(@Param("id") String id);

	@Update("UPDATE app_users SET login_id=#{loginId}, role=#{role}, enabled=#{enabled}, updated_at=CURRENT_TIMESTAMP WHERE id=#{id}")
	int updateProfile(@Param("id") String id, @Param("loginId") String loginId, @Param("role") String role, @Param("enabled") boolean enabled);

	@Update("UPDATE app_users SET password_hash=#{hash}, must_change_password=#{mustChange}, updated_at=CURRENT_TIMESTAMP WHERE id=#{id}")
	int updatePassword(@Param("id") String id, @Param("hash") String hash, @Param("mustChange") boolean mustChange);

	@Select("SELECT id, name, kind, reference_date AS \"referenceDate\", owner_user_id AS \"ownerUserId\" FROM workspaces ORDER BY created_at,id")
	List<Map<String,Object>> workspacesWithOwners();

	@Select("SELECT owner_user_id FROM workspaces WHERE id=#{workspaceId}")
	String workspaceOwner(@Param("workspaceId") String workspaceId);

	@Update("UPDATE workspaces SET owner_user_id=#{userId}, updated_at=CURRENT_TIMESTAMP WHERE id=#{workspaceId}")
	int setWorkspaceOwner(@Param("workspaceId") String workspaceId, @Param("userId") String userId);

	@Update("UPDATE workspaces SET owner_user_id=#{userId} WHERE owner_user_id IS NULL")
	int claimUnownedWorkspaces(@Param("userId") String userId);
}
