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
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import com.taskmailassist.mapper.UserMapper;

@Configuration
public class SecurityConfig {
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
			UserMapper users) throws Exception {
		http.authenticationProvider(provider)
			.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
			.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/login", "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
				.requestMatchers("/h2-console/**").permitAll()
				.requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
				.requestMatchers("/api/profile/**", "/profile/**").authenticated()
				.requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("ADMIN", "MEMBER", "VIEWER")
				.requestMatchers("/api/**").hasAnyRole("ADMIN", "MEMBER")
				.anyRequest().authenticated())
			.formLogin(form -> form.loginPage("/login").loginProcessingUrl("/login")
				.usernameParameter("loginId").passwordParameter("password")
				.defaultSuccessUrl("/", true).failureUrl("/login?error").permitAll())
			.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout")
				.invalidateHttpSession(true).clearAuthentication(true).deleteCookies("JSESSIONID"))
			.addFilterBefore(new MustChangePasswordFilter(users), UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}
}
