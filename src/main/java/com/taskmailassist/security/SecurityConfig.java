package com.taskmailassist.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.beans.factory.ObjectProvider;
import com.taskmailassist.service.DemoSessionService;
import com.taskmailassist.security.DemoSessionFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import com.taskmailassist.mapper.UserMapper;

@Configuration
public class SecurityConfig {
	public static final String LOGIN_FAILURE_SESSION_KEY = "TASKMAIL_LOGIN_FAILURE";
	@Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

	@Bean UserDetailsService userDetailsService(UserMapper users) {
		return loginId -> {
			var user = users.findByLoginId(loginId.trim());
			if (user == null) throw new org.springframework.security.core.userdetails.UsernameNotFoundException("Invalid login");
			return TaskMailPrincipal.from(user);
		};
	}

	@Bean DaoAuthenticationProvider authenticationProvider(UserDetailsService users, PasswordEncoder encoder) {
		var provider = new DaoAuthenticationProvider(users);
		provider.setPasswordEncoder(encoder);
		return provider;
	}

	@Bean @ConditionalOnWebApplication(type=ConditionalOnWebApplication.Type.SERVLET)
	SecurityFilterChain securityFilterChain(HttpSecurity http, DaoAuthenticationProvider provider,
			UserMapper users, ObjectProvider<DemoSessionService> demoProvider,
			ObjectProvider<DemoSessionFilter> demoFilterProvider) throws Exception {
		var demo=demoProvider.getIfAvailable();
		http.authenticationProvider(provider)
			.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
			.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
			.authorizeHttpRequests(auth -> {
				auth
				.requestMatchers("/login", "/demo/start", "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
				;
				if(demo!=null) auth.requestMatchers("/oauth/**", "/api/workspaces/*/mail-integrations/outlook/authorize").denyAll();
				auth
				.requestMatchers("/h2-console/**").permitAll()
				.requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
				.requestMatchers("/api/profile/**", "/profile/**").hasAnyRole("ADMIN", "MEMBER", "VIEWER")
				.requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("ADMIN", "MEMBER", "VIEWER", "DEMO")
				.requestMatchers("/api/**").hasAnyRole("ADMIN", "MEMBER", "DEMO");
				auth.anyRequest().authenticated();
			})
			.formLogin(form -> form.loginPage("/login").loginProcessingUrl("/login")
				.usernameParameter("loginId").passwordParameter("password")
				.defaultSuccessUrl("/", true).failureHandler((request,response,exception) -> {
					request.getSession(true).setAttribute(LOGIN_FAILURE_SESSION_KEY, Boolean.TRUE);
					response.sendRedirect(request.getContextPath() + "/login?error");
				}).permitAll())
			.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout")
				.invalidateHttpSession(true).clearAuthentication(true).deleteCookies("JSESSIONID"))
			.addFilterBefore(new MustChangePasswordFilter(users), UsernamePasswordAuthenticationFilter.class);
		if(demo!=null) {
			http.logout(logout -> logout.addLogoutHandler((request,response,authentication)->{
				var session=request.getSession(false); Object id=session==null?null:session.getAttribute(DemoSessionService.SESSION_KEY);
				if(id!=null)demo.end(String.valueOf(id));
			}));
			DemoSessionFilter filter=demoFilterProvider.getIfAvailable(); if(filter!=null)http.addFilterAfter(filter,org.springframework.security.web.access.intercept.AuthorizationFilter.class);
		}
		return http.build();
	}
}
