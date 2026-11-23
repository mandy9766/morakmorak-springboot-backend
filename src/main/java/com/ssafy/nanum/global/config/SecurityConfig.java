package com.ssafy.nanum.global.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.error.ErrorResponse;
import com.ssafy.nanum.global.security.MemberStatusFilter;
import com.ssafy.nanum.global.security.jwt.JwtAuthenticationEntryPoint;
import com.ssafy.nanum.global.security.jwt.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final MemberStatusFilter memberStatusFilter;
	private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
	private final ObjectMapper objectMapper;

	public SecurityConfig(
		JwtAuthenticationFilter jwtAuthenticationFilter,
		MemberStatusFilter memberStatusFilter,
		JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
		ObjectMapper objectMapper
	) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
		this.memberStatusFilter = memberStatusFilter;
		this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
		this.objectMapper = objectMapper;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
			.csrf(AbstractHttpConfigurer::disable)
			.cors(cors -> {
			})
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.exceptionHandling(exception -> exception
				.authenticationEntryPoint(jwtAuthenticationEntryPoint)
				.accessDeniedHandler((request, response, accessDeniedException) ->
					writeError(response, ErrorCode.FORBIDDEN))
			)
			.authorizeHttpRequests(authorize -> authorize
				.requestMatchers("/api/auth/**").permitAll()
				.requestMatchers("/api/payments/webhooks/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/posts", "/api/posts/*").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/notices/**").permitAll()
				.requestMatchers("/static/uploads/**").permitAll()
				.requestMatchers("/ws-stomp/**").permitAll()
				.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
				.requestMatchers("/api/admin/**").hasRole("ADMIN")
				.anyRequest().authenticated()
			)
			.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
			.addFilterAfter(memberStatusFilter, JwtAuthenticationFilter.class)
			.build();
	}

	private void writeError(HttpServletResponse response, ErrorCode errorCode) throws java.io.IOException {
		response.setStatus(errorCode.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getWriter(), ErrorResponse.of(errorCode));
	}
}
