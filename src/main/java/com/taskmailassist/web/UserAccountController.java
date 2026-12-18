package com.taskmailassist.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import com.taskmailassist.service.UserAccountService;

@RestController
public class UserAccountController {
	private final UserAccountService accounts;
	public UserAccountController(UserAccountService accounts){this.accounts=accounts;}
	@GetMapping("/api/profile") public Map<String,Object> profile(){return accounts.profile();}
	@PutMapping("/api/profile/login-id") @ResponseStatus(HttpStatus.NO_CONTENT)
	public void loginId(@RequestBody Map<String,String> body,HttpServletRequest request){accounts.updateLoginId(body.get("loginId"));if(request.getSession(false)!=null)request.getSession(false).invalidate();org.springframework.security.core.context.SecurityContextHolder.clearContext();}
	@PostMapping("/api/profile/password") @ResponseStatus(HttpStatus.NO_CONTENT)
	public void password(@RequestBody Map<String,String> body){accounts.changePassword(body.get("currentPassword"),body.get("newPassword"));}
	@GetMapping("/api/admin/users") public Object list(){return accounts.listUsers();}
	@PostMapping("/api/admin/users") public Object create(@RequestBody Map<String,String> body){return accounts.create(body.get("loginId"),body.get("role"));}
	@PutMapping("/api/admin/users/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable String id,@RequestBody Map<String,Object> body){accounts.update(id,body.get("loginId") instanceof String s?s:null,body.get("role") instanceof String s?s:null,Boolean.TRUE.equals(body.get("enabled")));}
	@PostMapping("/api/admin/users/{id}/reset-password") public Object reset(@PathVariable String id){return Map.of("temporaryPassword",accounts.resetPassword(id));}
	@GetMapping("/api/admin/workspaces") public Object workspaces(){return accounts.listWorkspaces();}
	@PutMapping("/api/admin/workspaces/{id}/owner") @ResponseStatus(HttpStatus.NO_CONTENT)
	public void owner(@PathVariable String id,@RequestBody Map<String,String> body){accounts.assignWorkspace(id,body.get("loginId"));}
}
