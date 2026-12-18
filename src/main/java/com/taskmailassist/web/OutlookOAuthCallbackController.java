package com.taskmailassist.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;
import com.taskmailassist.service.MailIntegrationService;

@RestController
public class OutlookOAuthCallbackController {
    private final MailIntegrationService service;
    public OutlookOAuthCallbackController(MailIntegrationService service){this.service=service;}

    @GetMapping("/oauth/outlook/callback")
    public RedirectView callback(@RequestParam(required=false)String code,
                                 @RequestParam(required=false)String error,
                                 @RequestParam(required=false)String state,
                                 @RequestParam(name="error_description",required=false)String errorDescription,
                                 HttpSession session){
        String savedState=String.valueOf(session.getAttribute("OUTLOOK_OAUTH_STATE"));
        String workspace=String.valueOf(session.getAttribute("OUTLOOK_OAUTH_WORKSPACE"));
        String verifier=String.valueOf(session.getAttribute("OUTLOOK_OAUTH_VERIFIER"));
        String savedUser=String.valueOf(session.getAttribute("OUTLOOK_OAUTH_USER"));
        session.removeAttribute("OUTLOOK_OAUTH_STATE");
        session.removeAttribute("OUTLOOK_OAUTH_WORKSPACE");
        session.removeAttribute("OUTLOOK_OAUTH_VERIFIER");
        session.removeAttribute("OUTLOOK_OAUTH_USER");
        if(state==null||savedState.equals("null")||!savedState.equals(state))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid OAuth state");
        if(error!=null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Microsoft authorization denied: "+(errorDescription==null?error:errorDescription));
        if(code==null||code.isBlank()||workspace.equals("null")||verifier.equals("null")||savedUser.equals("null")||!savedUser.equals(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid Microsoft authorization callback");
        service.outlookCallback(workspace,code,verifier);
        return new RedirectView("/?mail=outlook-connected&workspace="+workspace);
    }
}
