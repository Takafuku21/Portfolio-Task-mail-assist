package com.taskmailassist.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import com.taskmailassist.mapper.UserMapper;
import com.taskmailassist.service.TaskService;
import com.taskmailassist.service.UserAccountService;
import com.taskmailassist.model.TaskWriteRequest;
import java.util.List;
import java.util.Map;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTests {
	@Autowired MockMvc mvc;
	@Autowired UserAccountService accounts;
	@Autowired UserMapper users;
	@Autowired TaskService tasks;
	private static final String ADMIN="test-admin";
	private static org.springframework.test.web.servlet.request.RequestPostProcessor admin(){return SecurityMockMvcRequestPostProcessors.user(ADMIN).roles("ADMIN");}
	private static org.springframework.test.web.servlet.request.RequestPostProcessor csrf(){return SecurityMockMvcRequestPostProcessors.csrf();}
	@Test void removedDemoPrincipalCannotTrapTheLoginPageInARedirectLoop() throws Exception {
		var principal=new com.taskmailassist.security.TaskMailPrincipal("removed-demo-user","expired-demo","","DEMO",true,false);
		var context=SecurityContextHolder.createEmptyContext();
		context.setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities()));
		var session=new org.springframework.mock.web.MockHttpSession();
		session.setAttribute(org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,context);
		mvc.perform(get("/login").session(session)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?expired"));
		org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
		mvc.perform(get("/login?expired")).andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Your demo session expired")));
	}
	@Test void removedNormalPrincipalIsSignedOutAndCanReopenLogin() throws Exception {
		var principal=new com.taskmailassist.security.TaskMailPrincipal("removed-normal-user","removed-member","","MEMBER",true,false);
		var context=SecurityContextHolder.createEmptyContext();
		context.setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities()));
		var session=new org.springframework.mock.web.MockHttpSession();
		session.setAttribute(org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,context);
		mvc.perform(get("/login").session(session)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?disabled"));
		org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
		mvc.perform(get("/login?disabled")).andExpect(status().isOk());
	}

	@Test void loginSuccessAndFailureAndAnonymousApiAreProtected() throws Exception {
		mvc.perform(get("/login")).andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"loginId\"")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Task Mail Assist")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Make trade workflows more efficient.")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("/css/login-citrus.css")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")))
			.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("readonly"))));
		mvc.perform(post("/login").with(SecurityMockMvcRequestPostProcessors.anonymous())
				.param("loginId",ADMIN).param("password","test-only-bootstrap-password"))
			.andExpect(status().isForbidden());
		mvc.perform(post("/login").with(SecurityMockMvcRequestPostProcessors.anonymous()).with(csrf())
				.param("loginId",ADMIN).param("password","test-only-bootstrap-password"))
			.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/"));
		mvc.perform(post("/login").with(SecurityMockMvcRequestPostProcessors.anonymous()).with(csrf())
				.param("loginId",ADMIN).param("password","wrong-password"))
			.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error"));
		mvc.perform(get("/api/workspaces").with(SecurityMockMvcRequestPostProcessors.anonymous()))
			.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
	}

	@Test void csfrIsRequiredAndViewerIsReadOnlyAndWorkspaceScoped() throws Exception {
		mvc.perform(put("/api/workspaces/security-viewer-ws").with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Viewer workspace\",\"kind\":\"general\",\"referenceDate\":\"2026-12-18\",\"columns\":[{\"id\":\"task\",\"name\":\"Task\",\"type\":\"text\"}]}"))
			.andExpect(status().isNoContent());
		mvc.perform(put("/api/workspaces/security-viewer-ws/tasks/owned").with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"values\":{\"task\":\"Visible\"}}"));
		String created=mvc.perform(post("/api/admin/users").with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"loginId\":\"viewer-user\",\"role\":\"VIEWER\"}"))
			.andExpect(status().isOk()).andExpect(jsonPath("$.temporaryPassword").exists()).andExpect(jsonPath("$.passwordHash").doesNotExist())
			.andReturn().getResponse().getContentAsString();
		mvc.perform(put("/api/admin/workspaces/security-viewer-ws/owner").with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"loginId\":\"viewer-user\"}"))
			.andExpect(status().isNoContent());
		mvc.perform(get("/api/workspaces/security-viewer-ws/tasks").with(SecurityMockMvcRequestPostProcessors.user("viewer-user").roles("VIEWER")))
			.andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("owned"));
		mvc.perform(put("/api/workspaces/security-viewer-ws/tasks/owned").with(SecurityMockMvcRequestPostProcessors.user("viewer-user").roles("VIEWER"))
				.with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"values\":{\"task\":\"Changed\"}}"))
			.andExpect(status().isForbidden());
		mvc.perform(get("/api/workspaces/security-viewer-ws/documents/missing/file").with(SecurityMockMvcRequestPostProcessors.user("another-user").roles("MEMBER")))
			.andExpect(status().isForbidden());
		mvc.perform(put("/api/workspaces/security-viewer-ws/tasks/owned").with(admin()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"values\":{\"task\":\"No csrf\"}}"))
			.andExpect(status().isForbidden());
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("viewer-user","n/a",List.of(new SimpleGrantedAuthority("ROLE_VIEWER"))));
		org.assertj.core.api.Assertions.assertThatThrownBy(()->tasks.save("security-viewer-ws","owned",new TaskWriteRequest(Map.of("task","Service denial"))))
				.isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
		SecurityContextHolder.clearContext();
	}

	@Test void passwordChangeMustChangeFlagAndAccountDisableAreEnforced() throws Exception {
		String created=mvc.perform(post("/api/admin/users").with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"loginId\":\"password-user\",\"role\":\"MEMBER\"}"))
			.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String temporary=tools.jackson.databind.json.JsonMapper.builder().build().readTree(created).get("temporaryPassword").asString();
		mvc.perform(get("/api/profile").with(SecurityMockMvcRequestPostProcessors.user("password-user").roles("MEMBER")))
			.andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(true));
		mvc.perform(post("/api/profile/password").with(SecurityMockMvcRequestPostProcessors.user("password-user").roles("MEMBER")).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"currentPassword\":\""+temporary+"\",\"newPassword\":\"new-long-password-for-test-42\"}"))
			.andExpect(status().isNoContent());
		mvc.perform(get("/api/profile").with(SecurityMockMvcRequestPostProcessors.user("password-user").roles("MEMBER")))
			.andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(false));
		mvc.perform(put("/api/profile/login-id").with(SecurityMockMvcRequestPostProcessors.user("password-user").roles("MEMBER")).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{\"loginId\":\"renamed-password-user\"}"))
			.andExpect(status().isNoContent());
		org.assertj.core.api.Assertions.assertThat(users.findByLoginId("password-user")).isNull();
		String adminId=users.findByLoginId(ADMIN).id();
		mvc.perform(put("/api/admin/users/"+adminId).with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"loginId\":\"test-admin\",\"role\":\"ADMIN\",\"enabled\":false}"))
			.andExpect(status().isConflict());
		String userId=users.findByLoginId("renamed-password-user").id();
		mvc.perform(put("/api/admin/users/"+userId).with(admin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"loginId\":\"renamed-password-user\",\"role\":\"MEMBER\",\"enabled\":false}"))
			.andExpect(status().isNoContent());
		mvc.perform(get("/api/profile").with(SecurityMockMvcRequestPostProcessors.user("renamed-password-user").roles("MEMBER")))
			.andExpect(status().isForbidden());
		mvc.perform(post("/login").with(SecurityMockMvcRequestPostProcessors.anonymous()).with(csrf())
				.param("loginId","renamed-password-user").param("password","new-long-password-for-test-42"))
			.andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login?error"));
	}
}
