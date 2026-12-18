package com.taskmailassist.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
@org.springframework.context.annotation.Import(LegacyAuthenticatedMockMvcConfig.class)
class HomeControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void homeRendersTheTaskMailWorkspace() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("TASKMAIL ASSIST")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("/css/taskmail.css")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("/js/taskmail-persistence.js")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("/js/taskmail.js")));
		mockMvc.perform(get("/"))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("/js/taskmail-phase3.js")));
	}

	@Test
	void workspaceAssetsAreServed() throws Exception {
		mockMvc.perform(get("/css/taskmail.css"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith("text/css"));
		mockMvc.perform(get("/js/taskmail.js"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith("text/javascript"));
		mockMvc.perform(get("/js/taskmail-phase3.js"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith("text/javascript"));
	}
}
