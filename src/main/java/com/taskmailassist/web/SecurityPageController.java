package com.taskmailassist.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.taskmailassist.security.TaskMailPrincipal;
import com.taskmailassist.service.UserAccountService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Controller
public class SecurityPageController {
	private final UserAccountService accounts;
	public SecurityPageController(UserAccountService accounts){this.accounts=accounts;}
	@GetMapping("/login") public String login(){return "login";}
	@GetMapping("/profile") public String profile(Model model,@AuthenticationPrincipal TaskMailPrincipal user){model.addAttribute("account",accounts.profile());model.addAttribute("user",user);return "profile";}
	@GetMapping("/admin/users") public String users(@AuthenticationPrincipal TaskMailPrincipal user,Model model){model.addAttribute("user",user);return "users";}
}
