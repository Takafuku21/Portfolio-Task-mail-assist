package com.taskmailassist.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.taskmailassist.mapper.UserMapper;

@Service
public class WorkspaceAccessService {
	private final UserMapper users;
	public WorkspaceAccessService(UserMapper users) { this.users = users; }

	public String currentUserId() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !auth.isAuthenticated() || auth.getName() == null) throw new AccessDeniedException("Authentication required");
		var user = users.findByLoginId(auth.getName());
		if (user == null || !user.enabled()) throw new AccessDeniedException("Active account required");
		return user.id();
	}
	public boolean isAdmin() { return hasRole("ADMIN"); }
	public boolean isViewer() { return hasRole("VIEWER"); }
	private boolean hasRole(String role) {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
	}
	public void requireRead(String workspaceId) { requireWorkspace(workspaceId, false); }
	public void requireWrite(String workspaceId) { requireWorkspace(workspaceId, true); }
	public void requireWorkspace(String workspaceId, boolean write) {
		String userId = currentUserId();
		if (isAdmin()) return;
		if (write && isViewer()) throw new AccessDeniedException("Viewer accounts are read only");
		String owner = users.workspaceOwner(workspaceId);
		if (owner == null || !owner.equals(userId)) throw new AccessDeniedException("Workspace access denied");
	}
	public void requireAdmin() {
		currentUserId();
		if (!isAdmin()) throw new AccessDeniedException("Administrator role required");
	}
	public String requireCreateWorkspace() {
		String id=currentUserId();
		if(isViewer()) throw new AccessDeniedException("Viewer accounts cannot create workspaces");
		return id;
	}
}
