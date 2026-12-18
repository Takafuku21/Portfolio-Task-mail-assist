package com.taskmailassist.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;

@TestConfiguration
public class LegacyAuthenticatedMockMvcConfig {
	@Bean MockMvcBuilderCustomizer authenticatedRequestsForLegacyTests(){
		return builder -> builder.defaultRequest(get("/").with(user("test-admin").roles("ADMIN")).with(csrf()));
	}
}
