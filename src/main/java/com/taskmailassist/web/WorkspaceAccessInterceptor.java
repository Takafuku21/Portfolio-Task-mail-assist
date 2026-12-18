package com.taskmailassist.web;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import com.taskmailassist.service.WorkspaceAccessService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class WorkspaceAccessInterceptor implements HandlerInterceptor {
	private final WorkspaceAccessService access;
	public WorkspaceAccessInterceptor(WorkspaceAccessService access) { this.access=access; }
	@Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
		Object raw=request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		if (!(raw instanceof java.util.Map<?,?> vars)) return true;
		Object id=vars.containsKey("workspaceId")?vars.get("workspaceId"):vars.get("ws");
		if(id==null)return true;
		String workspaceId=String.valueOf(id);
		boolean write=!HttpMethod.GET.matches(request.getMethod())&&!HttpMethod.HEAD.matches(request.getMethod())&&!HttpMethod.OPTIONS.matches(request.getMethod());
		if(write)access.requireWrite(workspaceId);else access.requireRead(workspaceId);
		return true;
	}
}
