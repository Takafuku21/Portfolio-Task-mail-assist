package com.taskmailassist.web;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limit simultaneous multipart and POI allocations on small application instances. */
@Component
public class DocumentCapacityFilter extends OncePerRequestFilter {
    private final Semaphore slots=new Semaphore(2,true);
    @Override protected boolean shouldNotFilter(HttpServletRequest request){
        return !request.getRequestURI().matches(".*/api/workspaces/[^/]+/documents(?:/.*)?");
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
        if(!slots.tryAcquire()){response.setHeader("Retry-After","1");response.sendError(429,"Document service busy. Retry shortly.");return;}
        try{chain.doFilter(request,response);}finally{slots.release();}
    }
}
