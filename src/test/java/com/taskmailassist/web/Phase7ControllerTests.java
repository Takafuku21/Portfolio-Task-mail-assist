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
import com.taskmailassist.service.Phase7Service;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
@org.springframework.security.test.context.support.WithMockUser(username="test-admin",roles={"ADMIN"})
@org.springframework.context.annotation.Import(LegacyAuthenticatedMockMvcConfig.class)
class Phase7ControllerTests {
 @Autowired MockMvc mvc; @Autowired JsonMapper json; @Autowired Phase7Service phase7;
 private void workspace(String id) throws Exception {
  mvc.perform(put("/api/workspaces/"+id).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Phase7\",\"kind\":\"general\",\"referenceDate\":\"2026-12-14\",\"columns\":[{\"id\":\"task\",\"name\":\"Task\",\"type\":\"text\"},{\"id\":\"status\",\"name\":\"Status\",\"type\":\"text\"}]}")).andExpect(status().isNoContent());
  mvc.perform(put("/api/workspaces/"+id+"/tasks/t1").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"values\":{\"task\":\"Follow up\",\"status\":\"Open\"}}"));
 }
 @Test void timerReminderAndNotificationArePersistentAndScoped() throws Exception {
  workspace("p7-clock");
  String timer=mvc.perform(post("/api/workspaces/p7-clock/phase7/timers").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"taskId\":\"t1\",\"durationSeconds\":60}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY")).andReturn().getResponse().getContentAsString();
  String timerId=json.readTree(timer).get("id").asString();
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/start").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/pause").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAUSED"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/resume").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/stop").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("STOPPED"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/start").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/timers/"+timerId+"/reset").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY"));
  mvc.perform(post("/api/workspaces/p7-clock/phase7/reminders").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Due reminder\",\"body\":\"Review\",\"notifyAt\":\"2020-01-01T09:00:00\"}")).andExpect(status().isOk());
  phase7.poll();
  mvc.perform(get("/api/workspaces/p7-clock/phase7/notifications")).andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Due reminder"));
  mvc.perform(get("/api/workspaces/other/phase7/timers")).andExpect(status().isNotFound());
 }
 @Test void ruleIsSavedDisabledTestedAndManuallyExecutedWithoutSending() throws Exception {
  workspace("p7-rule");
  String response=mvc.perform(post("/api/workspaces/p7-rule/phase7/rules").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Open tasks\",\"triggerType\":\"DAILY\",\"config\":{\"frequency\":\"DAILY\",\"time\":\"09:00\"},\"conditions\":[{\"columnId\":\"status\",\"operator\":\"EQ\",\"value\":\"Open\"}],\"actions\":[{\"type\":\"NOTIFICATION\",\"title\":\"Rule match\",\"body\":\"Matched\"}]}"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false)).andReturn().getResponse().getContentAsString();
  String id=json.readTree(response).get("id").asString();
  mvc.perform(post("/api/workspaces/p7-rule/phase7/rules/"+id+"/test").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("t1"));
  mvc.perform(post("/api/workspaces/p7-rule/phase7/rules/"+id+"/run").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUCCESS"));
  mvc.perform(get("/api/workspaces/p7-rule/phase7/executions")).andExpect(status().isOk()).andExpect(jsonPath("$[0].targetCount").value(1));
  mvc.perform(get("/api/workspaces/p7-rule/phase7/notifications")).andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Rule match"));
  mvc.perform(post("/api/workspaces/p7-rule/phase7/rules/"+id+"/enabled").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}")).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true));
  assertThat(id).isNotBlank();
 }
}
