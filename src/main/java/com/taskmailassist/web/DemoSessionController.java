package com.taskmailassist.web;

import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;
import com.taskmailassist.model.AppUser;
import com.taskmailassist.security.TaskMailPrincipal;
import com.taskmailassist.service.DemoSessionService;

@Controller @Profile("demo") @RequiredArgsConstructor
public class DemoSessionController {
    private final DemoSessionService demos;
    @RequestMapping(path="/demo/start",method={RequestMethod.GET,RequestMethod.POST})
    public RedirectView start(HttpServletRequest request) {
        var current=SecurityContextHolder.getContext().getAuthentication();
        if(current!=null&&current.isAuthenticated()&&!current.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ANONYMOUS"))
                &&!current.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_DEMO")))
            return new RedirectView("/");
        HttpSession session=request.getSession(true);
        synchronized(session) {
            Object existing=session.getAttribute(DemoSessionService.SESSION_KEY);
            if(existing!=null&&demos.valid(String.valueOf(existing)))return new RedirectView("/");
            if(existing!=null)session.removeAttribute(DemoSessionService.SESSION_KEY);
            Map<String,Object> started=demos.start(); AppUser user=(AppUser)started.get("user"); String id=String.valueOf(started.get("sessionId"));
            var principal=TaskMailPrincipal.from(user);
            var auth=new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities());
            var context=SecurityContextHolder.createEmptyContext(); context.setAuthentication(auth); SecurityContextHolder.setContext(context);
            session.setAttribute(DemoSessionService.SESSION_KEY,id);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,context);
        }
        return new RedirectView("/");
    }
    @GetMapping("/api/demo/session") @ResponseBody
    public Map<String,Object> status(HttpSession session) {
        Object id=session.getAttribute(DemoSessionService.SESSION_KEY);
        return id==null?Map.of("active",false):demos.status(String.valueOf(id));
    }
    @PostMapping("/api/demo/session/continue") @ResponseBody
    public Map<String,Object> keepAlive(HttpSession session) {
        Object id=session.getAttribute(DemoSessionService.SESSION_KEY);
        if(id==null||!demos.valid(String.valueOf(id)))return Map.of("active",false);
        demos.touch(String.valueOf(id)); return demos.status(String.valueOf(id));
    }
    @PostMapping("/api/demo/reset") @ResponseBody
    public Map<String,Object> reset(HttpSession session) {
        Object id=session.getAttribute(DemoSessionService.SESSION_KEY);
        if(id==null)return Map.of("active",false);
        demos.touch(String.valueOf(id));
        demos.reset(String.valueOf(id)); return Map.of("active",true);
    }
}
