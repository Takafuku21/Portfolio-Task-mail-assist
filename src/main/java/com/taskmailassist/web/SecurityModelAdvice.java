package com.taskmailassist.web;

import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import com.taskmailassist.security.TaskMailPrincipal;

@ControllerAdvice
public class SecurityModelAdvice {
	@ModelAttribute("currentUser") public Map<String,Object> currentUser(){
		Authentication auth=SecurityContextHolder.getContext().getAuthentication();
		if(auth==null||!auth.isAuthenticated())return Map.of("id","","loginId","","role","","admin",false);
		String role=auth.getAuthorities().stream().map(a->a.getAuthority()).filter(a->a.startsWith("ROLE_")).findFirst().orElse("");
		String id=auth.getPrincipal() instanceof TaskMailPrincipal p?p.id():"";
		return Map.of("id",id,"loginId",auth.getName(),"role",role,"admin",role.equals("ROLE_ADMIN"));
	}
}
