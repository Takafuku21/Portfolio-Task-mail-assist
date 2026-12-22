package com.taskmailassist.service;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;

import com.taskmailassist.mapper.UserMapper;
import com.taskmailassist.model.AppUser;

@Component
@Profile("!demo")
public class InitialAdministrator implements ApplicationRunner {
	private final UserMapper users;
	private final PasswordEncoder encoder;
	private final String loginId;
	private final String password;

	public InitialAdministrator(UserMapper users, PasswordEncoder encoder,
			@Value("${taskmail.bootstrap.admin-username:}") String loginId,
			@Value("${taskmail.bootstrap.admin-password:}") String password) {
		this.users = users; this.encoder = encoder; this.loginId = loginId; this.password = password;
	}

	@Override @Transactional public void run(ApplicationArguments args) {
		if (users.count() == 0) {
			if (loginId.isBlank() || password.length() < 14)
				throw new IllegalStateException("Set TASKMAIL_ADMIN_USERNAME and a TASKMAIL_ADMIN_PASSWORD of at least 14 characters to initialize the first administrator.");
			users.insert(new AppUser(UUID.randomUUID().toString(), loginId.trim(), encoder.encode(password), "ADMIN", true, true));
		}
		var firstAdmin = users.list().stream().filter(u -> "ADMIN".equals(u.get("role")) && Boolean.TRUE.equals(u.get("enabled"))).findFirst();
		if(firstAdmin.isEmpty()) throw new IllegalStateException("At least one enabled ADMIN account must exist.");
		users.claimUnownedWorkspaces(String.valueOf(firstAdmin.get().get("id")));
	}
}
