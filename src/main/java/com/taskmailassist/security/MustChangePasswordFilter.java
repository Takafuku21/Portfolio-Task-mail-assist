package com.taskmailassist.security;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.taskmailassist.mapper.UserMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

final class MustChangePasswordFilter extends OncePerRequestFilter {
	private final UserMapper users;
	MustChangePasswordFilter(UserMapper users) { this.users = users; }

	@Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof TaskMailPrincipal p) {
			var current = users.findById(p.id());
			String path = request.getRequestURI().substring(request.getContextPath().length());
			boolean allowed = path.equals("/profile") || path.startsWith("/api/profile/")
					|| path.equals("/login") || path.equals("/logout") || path.startsWith("/css/") || path.startsWith("/js/");
			if (current == null || !current.enabled()) {
				// Clear the persisted context too, otherwise even /login keeps redirecting.
				new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
						.logout(request, response, auth);
				response.sendRedirect(request.getContextPath() + ("DEMO".equals(p.role()) ? "/login?expired" : "/login?disabled"));
				return;
			}
			if (current.mustChangePassword() && !allowed) {
				if (path.startsWith("/api/")) response.sendError(428, "Password change required");
				else response.sendRedirect(request.getContextPath() + "/profile?passwordRequired");
				return;
			}
		}
		chain.doFilter(request, response);
	}
}
