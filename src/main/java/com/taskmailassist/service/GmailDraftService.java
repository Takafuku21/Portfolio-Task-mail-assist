package com.taskmailassist.service;

import java.util.*;
import org.springframework.stereotype.Service;

/** Placeholder for Phase 8-D. Gmail is deliberately not exposed before Outlook validation. */
@Service
public class GmailDraftService implements MailProvider {
    @Override public String provider(){return "GMAIL";}
    @Override public DraftResult createDraft(Map<String,Object> account, Map<String,Object> draft, List<Attachment> attachments){throw new IllegalStateException("Gmail integration is scheduled for Phase 8-D");}
}
