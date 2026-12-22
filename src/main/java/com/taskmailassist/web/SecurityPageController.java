package com.taskmailassist.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.taskmailassist.security.TaskMailPrincipal;
import com.taskmailassist.security.SecurityConfig;
import com.taskmailassist.service.UserAccountService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.beans.factory.annotation.Value;
import jakarta.servlet.http.HttpServletRequest;

@Controller
public class SecurityPageController {
	private final UserAccountService accounts;
	private final boolean demoMode;
	public SecurityPageController(UserAccountService accounts,@Value("${taskmail.demo.enabled:false}") boolean demoMode){this.accounts=accounts;this.demoMode=demoMode;}
	@GetMapping("/login") public String login(Model model,HttpServletRequest request){
		model.addAttribute("demoMode",demoMode);
		var session=request.getSession(false);
		boolean loginError=session!=null&&Boolean.TRUE.equals(session.getAttribute(SecurityConfig.LOGIN_FAILURE_SESSION_KEY));
		if(loginError)session.removeAttribute(SecurityConfig.LOGIN_FAILURE_SESSION_KEY);
		model.addAttribute("loginError",loginError);
		return "login";
	}
	@GetMapping("/profile") public String profile(Model model,@AuthenticationPrincipal TaskMailPrincipal user){model.addAttribute("account",accounts.profile());model.addAttribute("user",user);return "profile";}
	@GetMapping("/admin/users") public String users(@AuthenticationPrincipal TaskMailPrincipal user,Model model){model.addAttribute("user",user);return "users";}
}
