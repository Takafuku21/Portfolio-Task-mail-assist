package com.taskmailassist.security;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.stereotype.Component;
import com.taskmailassist.service.DemoSessionService;

@Profile("demo")
@Component
public class DemoSessionFilter extends OncePerRequestFilter {
    private final DemoSessionService demos;
    public DemoSessionFilter(DemoSessionService demos){this.demos=demos;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null&&auth.isAuthenticated()&&auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_DEMO"))) {
            HttpSession session=request.getSession(false); Object id=session==null?null:session.getAttribute(DemoSessionService.SESSION_KEY);
            if(id==null||!demos.valid(String.valueOf(id))) {
                SecurityContextHolder.clearContext(); if(session!=null)session.invalidate();
                if(request.getRequestURI().startsWith("/api/")){response.setStatus(401);response.setContentType("application/json");response.getWriter().write("{\"error\":\"demo session expired\"}");}
                else response.sendRedirect("/login?expired");
                return;
            }
            String path=request.getRequestURI();
            boolean poll=path.equals("/api/demo/session")||path.contains("/notifications")||path.endsWith("/timer/status");
            if(!poll&&(request.getMethod().equals("GET")&&path.equals("/")||"true".equals(request.getHeader("X-Demo-Interaction")))) demos.touch(String.valueOf(id));
        }
        chain.doFilter(request,response);
    }
}
