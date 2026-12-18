package com.taskmailassist.service;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.taskmailassist.mapper.UserMapper;
import com.taskmailassist.model.AppUser;

@Service
public class UserAccountService {
	private static final Pattern LOGIN = Pattern.compile("[A-Za-z0-9._@-]{3,120}");
	private static final Set<String> ROLES = Set.of("ADMIN", "MEMBER", "VIEWER");
	private final UserMapper users;
	private final PasswordEncoder passwords;
	private final WorkspaceAccessService access;
	private final SecureRandom random = new SecureRandom();

	public UserAccountService(UserMapper users, PasswordEncoder passwords, WorkspaceAccessService access) {
		this.users=users; this.passwords=passwords; this.access=access;
	}

	public Map<String,Object> profile() {
		String id=access.currentUserId(); AppUser u=users.findById(id);
		return Map.of("id",u.id(),"loginId",u.loginId(),"role",u.role(),"mustChangePassword",u.mustChangePassword());
	}
	public java.util.List<Map<String,Object>> listUsers() { access.requireAdmin(); return users.list(); }
	public java.util.List<Map<String,Object>> listWorkspaces() { access.requireAdmin(); return users.workspacesWithOwners(); }

	@Transactional public Map<String,Object> create(String loginId, String role) {
		access.requireAdmin(); validateLogin(loginId); validateRole(role);
		if (users.findByLoginId(loginId.trim())!=null) throw conflict("Login ID already exists");
		String temporary = temporaryPassword();
		AppUser user=new AppUser(UUID.randomUUID().toString(),loginId.trim(),passwords.encode(temporary),role,true,true);
		users.insert(user);
		return Map.of("id",user.id(),"loginId",user.loginId(),"role",user.role(),"enabled",true,"temporaryPassword",temporary);
	}

	@Transactional public void update(String id, String loginId, String role, boolean enabled) {
		access.requireAdmin(); validateLogin(loginId); validateRole(role);
		AppUser current=users.findById(id); if(current==null) throw missing();
		AppUser duplicate=users.findByLoginId(loginId.trim());
		if(duplicate!=null&&!duplicate.id().equals(id)) throw conflict("Login ID already exists");
		if ("ADMIN".equals(current.role()) && current.enabled() && (!enabled || !"ADMIN".equals(role)) && users.activeAdminCount()<=1)
			throw new ResponseStatusException(HttpStatus.CONFLICT,"The last active administrator cannot be disabled or demoted");
		users.updateProfile(id,loginId.trim(),role,enabled);
	}

	@Transactional public String resetPassword(String id) {
		access.requireAdmin(); if(users.findById(id)==null) throw missing();
		String temporary=temporaryPassword(); users.updatePassword(id,passwords.encode(temporary),true); return temporary;
	}

	@Transactional public void updateLoginId(String next) {
		String id=access.currentUserId(); validateLogin(next);
		AppUser current=users.findByLoginId(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName());
		AppUser duplicate=users.findByLoginId(next.trim()); if(duplicate!=null&&!duplicate.id().equals(id)) throw conflict("Login ID already exists");
		users.updateProfile(id,next.trim(),current.role(),current.enabled());
	}

	@Transactional public void changePassword(String oldPassword,String newPassword) {
		String id=access.currentUserId(); AppUser current=users.findById(id);
		if(oldPassword==null||!passwords.matches(oldPassword,current.passwordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Current password is incorrect");
		validatePassword(newPassword);
		if(passwords.matches(newPassword,current.passwordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a different password");
		users.updatePassword(id,passwords.encode(newPassword),false);
	}

	@Transactional public void assignWorkspace(String workspaceId,String loginId) {
		access.requireAdmin(); AppUser user=users.findByLoginId(loginId);
		if(user==null||!user.enabled()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an active user");
		if(users.workspaceOwner(workspaceId)==null) throw missing(); users.setWorkspaceOwner(workspaceId,user.id());
	}

	public static void validatePassword(String password) {
		if(password==null||password.length()<14||password.length()>200||password.chars().anyMatch(Character::isISOControl))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password must be 14 to 200 characters");
	}
	private static void validateLogin(String login) { if(login==null||!LOGIN.matcher(login.trim()).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Login ID must be 3 to 120 letters, digits, dot, underscore, @ or hyphen"); }
	private static void validateRole(String role) { if(role==null||!ROLES.contains(role)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unknown role"); }
	private String temporaryPassword(){byte[] b=new byte[24];random.nextBytes(b);return "Ta9!"+Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
	private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND);}
	private static ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
}
