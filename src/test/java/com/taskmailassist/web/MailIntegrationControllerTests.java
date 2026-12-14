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

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class MailIntegrationControllerTests {
    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;

    private void workspaceAndDraft(String ws) throws Exception {
        mvc.perform(put("/api/workspaces/"+ws).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Mail test\",\"kind\":\"general\",\"referenceDate\":\"2026-12-14\",\"columns\":[{\"id\":\"task\",\"name\":\"Task\",\"type\":\"text\"}]}")).andExpect(status().isNoContent());
        mvc.perform(post("/api/workspaces/"+ws+"/phase5/drafts").contentType(MediaType.APPLICATION_JSON).content("{\"templateId\":\"\",\"recipientId\":\"\",\"to\":\"buyer@example.com\",\"cc\":\"\",\"bcc\":\"\",\"subject\":\"Phase 8 test\",\"body\":\"Draft body\",\"language\":\"en\",\"status\":\"draft\",\"taskIds\":[],\"kind\":\"email\"}")).andExpect(status().isOk());
    }

    @Test void outlookDemoDraftIsSavedOnceAndScoped() throws Exception {
        workspaceAndDraft("p8-demo");
        String accounts=mvc.perform(post("/api/workspaces/p8-demo/mail-integrations/demo/OUTLOOK")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String accountId=json.readTree(accounts).get("id").asText();
        String draft=mvc.perform(get("/api/workspaces/p8-demo/phase5/drafts")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String draftId=json.readTree(draft).get(0).get("id").asText();
        mvc.perform(post("/api/workspaces/p8-demo/mail-integrations/OUTLOOK/accounts/"+accountId+"/drafts/"+draftId))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUCCESS"));
        mvc.perform(post("/api/workspaces/p8-demo/mail-integrations/OUTLOOK/accounts/"+accountId+"/drafts/"+draftId))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ALREADY_SAVED"));
        mvc.perform(get("/api/workspaces/p8-demo/mail-integrations/histories")).andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("SUCCESS"));
        mvc.perform(delete("/api/workspaces/p8-demo/mail-integrations/accounts/"+accountId)).andExpect(status().isNoContent());
    }

    @Test void credentialsNotConfiguredIsReportedAsBadRequest() throws Exception {
        workspaceAndDraft("p8-config");
        mvc.perform(get("/api/workspaces/p8-config/mail-integrations/outlook/authorize"))
            .andExpect(status().isBadRequest());
    }

    @Test void accountAndDraftCannotCrossWorkspaceBoundary() throws Exception {
        workspaceAndDraft("p8-owner");
        String account=mvc.perform(post("/api/workspaces/p8-owner/mail-integrations/demo/OUTLOOK")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String accountId=json.readTree(account).get("id").asText();
        mvc.perform(post("/api/workspaces/p8-owner/mail-integrations/OUTLOOK/accounts/"+accountId+"/drafts/missing"))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/workspaces/other/mail-integrations/accounts"))
            .andExpect(status().isNotFound());
    }
}
