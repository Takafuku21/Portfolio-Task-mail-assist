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
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
@org.springframework.context.annotation.Import(LegacyAuthenticatedMockMvcConfig.class)
class Phase5ControllerTests {
 @Autowired MockMvc mvc;
 @Autowired JsonMapper objectMapper;
 @Test void contactsTemplatesGenerationAndDraftsArePersistedPerWorkspace() throws Exception {
  mvc.perform(put("/api/workspaces/p5-ws").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Phase5 test\",\"kind\":\"general\",\"referenceDate\":\"2026-12-14\",\"columns\":[{\"id\":\"task-name\",\"name\":\"Task\",\"type\":\"text\"}]}")).andExpect(status().isNoContent());
  String categories=mvc.perform(get("/api/workspaces/p5-ws/phase5/categories")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  String categoryId=objectMapper.readTree(categories).get(0).get("id").asString();
  String contact=String.format("{\"companyName\":\"Example Customer\",\"contactName\":\"Demo Contact\",\"email\":\"contact@example.com\",\"categoryId\":\"%s\",\"language\":\"ja\"}",categoryId);
  String createdContact=mvc.perform(post("/api/workspaces/p5-ws/phase5/contacts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(contact)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("contact@example.com")).andReturn().getResponse().getContentAsString();
  mvc.perform(post("/api/workspaces/p5-ws/phase5/contacts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"companyName\":\"Bad\",\"email\":\"not-an-email\"}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/workspaces/p5-ws/phase5/contacts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"companyName\":\"Bad image\",\"imageData\":\"data:image/png;base64,Zm9v\"}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/workspaces/p5-ws/phase5/contacts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"companyName\":\"Bad header\",\"email\":\"a@example.com\\nBcc:evil@example.com\"}")).andExpect(status().isBadRequest());
  String contactId=objectMapper.readTree(createdContact).get("id").asString();
  mvc.perform(post("/api/workspaces/p5-ws/phase5/contacts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(contact)).andExpect(status().isOk());
  String contactResponse=mvc.perform(get("/api/workspaces/p5-ws/phase5/contacts")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  assertThat(contactResponse).contains("Duplicate email");
  String template=mvc.perform(post("/api/workspaces/p5-ws/phase5/templates").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Task update\",\"kind\":\"email\",\"language\":\"ja\",\"subject\":\"{{column:task-name}} update\",\"body\":\"{{contact_name}}\\n{{task_table}}\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.id").exists()).andReturn().getResponse().getContentAsString();
  String templateId=objectMapper.readTree(template).get("id").asString();
  mvc.perform(post("/api/workspaces/p5-ws/phase5/templates").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Broken variables\",\"subject\":\"{{missing}}\",\"body\":\"text\"}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/workspaces/p5-ws/phase5/generate").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(String.format("{\"templateId\":\"%s\",\"contactId\":\"%s\",\"taskIds\":[]}",templateId,contactId))).andExpect(status().isBadRequest());
  mvc.perform(put("/api/workspaces/p5-ws/tasks/T-1").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"values\":{\"task-name\":\"Alpha\"}}")).andExpect(status().isOk());
  mvc.perform(post("/api/workspaces/p5-ws/phase5/mappings").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(String.format("{\"contactId\":\"%s\",\"productKey\":\"Alpha\",\"sourceColumnId\":\"task-name\"}",contactId))).andExpect(status().isNoContent());
  mvc.perform(get("/api/workspaces/p5-ws/phase5/mappings")).andExpect(status().isOk()).andExpect(jsonPath("$[0].contactId").value(contactId));
  mvc.perform(get("/api/workspaces/p5-ws/phase5/mappings/resolve").param("columnId","task-name").param("value","Alpha")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(contactId));
  String generation=String.format("{\"templateId\":\"%s\",\"contactId\":\"%s\",\"taskIds\":[\"T-1\"]}",templateId,contactId);
  mvc.perform(post("/api/workspaces/p5-ws/phase5/generate").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(generation)).andExpect(status().isOk()).andExpect(jsonPath("$[0].subject").value("Alpha update")).andExpect(jsonPath("$[0].body").exists());
  String draft=String.format("{\"templateId\":\"%s\",\"recipientId\":\"%s\",\"to\":\"contact@example.com\",\"subject\":\"Saved snapshot\",\"body\":\"Body\",\"language\":\"ja\",\"status\":\"draft\",\"taskIds\":[\"T-1\"]}",templateId,contactId);
  mvc.perform(post("/api/workspaces/p5-ws/phase5/drafts").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content(draft)).andExpect(status().isOk()).andExpect(jsonPath("$.subject").value("Saved snapshot"));
  mvc.perform(get("/api/workspaces/p5-ws/phase5/drafts")).andExpect(status().isOk()).andExpect(jsonPath("$[0].body").value("Body"));
  mvc.perform(get("/api/workspaces/other/phase5/contacts")).andExpect(status().isNotFound());
 }
}

