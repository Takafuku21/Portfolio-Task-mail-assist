package com.taskmailassist.service;

import java.util.*;
import org.springframework.stereotype.Service;

/** Placeholder for Phase 8-D. Gmail is deliberately not exposed before Outlook validation. */
@Service
public class GmailDraftService implements MailProvider {
    @Override public String provider(){return "GMAIL";}
    @Override public DraftResult createDraft(Map<String,Object> account, Map<String,Object> draft, List<Attachment> attachments){
        if("DEMO".equalsIgnoreCase(String.valueOf(account.get("mode")))) {
            if(!String.valueOf(draft.getOrDefault("to","")).isBlank() && (String.valueOf(draft.get("to")).contains("\r")||String.valueOf(draft.get("to")).contains("\n"))) throw new IllegalArgumentException("Invalid recipient header");
            return new DraftResult("demo-gmail-draft-"+UUID.randomUUID(),attachments.stream().map(a->"demo-attachment-"+a.id()).toList());
        }
        throw new IllegalStateException("Gmail integration is not configured in this application");
    }
}
