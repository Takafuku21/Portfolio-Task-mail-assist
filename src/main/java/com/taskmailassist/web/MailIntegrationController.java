package com.taskmailassist.web;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.view.RedirectView;
import java.security.SecureRandom;
import java.util.Base64;
import com.taskmailassist.service.MailIntegrationService;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/workspaces/{workspaceId}/mail-integrations")
public class MailIntegrationController {
    private final MailIntegrationService service;
    @GetMapping("/outlook/authorize")
    public RedirectView authorize(@PathVariable String workspaceId,HttpSession session){
        String state=Base64.getUrlEncoder().withoutPadding().encodeToString(random(32));
        String verifier=Base64.getUrlEncoder().withoutPadding().encodeToString(random(64));
        session.setAttribute("OUTLOOK_OAUTH_STATE",state);
        session.setAttribute("OUTLOOK_OAUTH_WORKSPACE",workspaceId);
        session.setAttribute("OUTLOOK_OAUTH_VERIFIER",verifier);
        session.setAttribute("OUTLOOK_OAUTH_USER",org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName());
        return new RedirectView(service.outlookAuthorizationUrl(workspaceId,state,verifier));
    }
    @GetMapping("/accounts") public Object accounts(@PathVariable String workspaceId){return service.accounts(workspaceId);}
    @PostMapping("/demo/{provider}") public Object demo(@PathVariable String workspaceId,@PathVariable String provider){return service.demoAccount(workspaceId,provider);}
    @GetMapping("/accounts/{id}") public Object status(@PathVariable String workspaceId,@PathVariable String id){return service.status(workspaceId,id);}
    @DeleteMapping("/accounts/{id}") public ResponseEntity<Void> disconnect(@PathVariable String workspaceId,@PathVariable String id){service.disconnect(workspaceId,id);return ResponseEntity.noContent().build();}
    @GetMapping("/mappings") public Object mappings(@PathVariable String workspaceId){return service.mappings(workspaceId);}
    @GetMapping("/mailbox") public Object mailbox(@PathVariable String workspaceId,@RequestParam(required=false)String provider){return service.mailbox(workspaceId,provider);}
    @PostMapping("/{provider}/accounts/{accountId}/drafts/{draftId}") public Object saveDraft(@PathVariable String workspaceId,@PathVariable String provider,@PathVariable String accountId,@PathVariable String draftId){return service.saveDraft(workspaceId,provider,accountId,draftId);}
    @GetMapping("/histories") public Object histories(@PathVariable String workspaceId){return service.histories(workspaceId);}
    private byte[] random(int size){byte[] b=new byte[size];new SecureRandom().nextBytes(b);return b;}
}
