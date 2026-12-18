package com.taskmailassist.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.taskmailassist.model.AppUser;

public record TaskMailPrincipal(String id, String username, String password, String role,
		boolean enabled, boolean mustChangePassword) implements UserDetails {
	public static TaskMailPrincipal from(AppUser user) {
		return new TaskMailPrincipal(user.id(), user.loginId(), user.passwordHash(), user.role(), user.enabled(), user.mustChangePassword());
	}
	@Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_" + role)); }
	@Override public String getPassword() { return password; }
	@Override public String getUsername() { return username; }
	@Override public boolean isEnabled() { return enabled; }
}
