package com.taskmailassist.model;

public record AppUser(String id, String loginId, String passwordHash, String role,
		boolean enabled, boolean mustChangePassword) {
}
