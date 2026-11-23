package com.ssafy.nanum.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.error.ErrorResponse;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class MemberStatusFilter extends OncePerRequestFilter {

	private final MemberService memberService;
	private final ObjectMapper objectMapper;

	public MemberStatusFilter(MemberService memberService, ObjectMapper objectMapper) {
		this.memberService = memberService;
		this.objectMapper = objectMapper;
	}

	@Override
	protected void doFilterInternal(
		HttpServletRequest request,
		HttpServletResponse response,
		FilterChain filterChain
	) throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
			filterChain.doFilter(request, response);
			return;
		}

		Member member = memberService.getById(principal.memberId());
		if (!member.isActive()) {
			SecurityContextHolder.clearContext();
			writeMemberNotActive(response);
			return;
		}

		filterChain.doFilter(request, response);
	}

	private void writeMemberNotActive(HttpServletResponse response) throws IOException {
		response.setStatus(ErrorCode.MEMBER_NOT_ACTIVE.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getWriter(), ErrorResponse.of(ErrorCode.MEMBER_NOT_ACTIVE));
	}
}
