package com.taskmailassist.service;

import java.util.List;
import java.util.Map;

/** Provider boundary. Implementations must create drafts only; no send operation exists. */
public interface MailProvider {
    String provider();
    DraftResult createDraft(Map<String,Object> account, Map<String,Object> draft, List<Attachment> attachments);
    default Map<String,Object> prepareAccount(Map<String,Object> account) { return account; }
    default String authorizationUrl(String state,String codeChallenge) { throw new IllegalStateException("OAuth is not implemented for "+provider()); }
    default Map<String,Object> exchangeAuthorizationCode(String code,String codeVerifier) { throw new IllegalStateException("OAuth is not implemented for "+provider()); }
    record Attachment(String id, String filename, String contentType, byte[] content) {}
    record DraftResult(String externalId, List<String> attachmentIds) {}
}
