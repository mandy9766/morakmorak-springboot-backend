package com.ssafy.nanum.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class MemberStatusFilterTest {

	private MemberService memberService;
	private MemberStatusFilter filter;

	@BeforeEach
	void setUp() {
		memberService = Mockito.mock(MemberService.class);
		filter = new MemberStatusFilter(memberService, new ObjectMapper());
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void activeMemberPassesFilter() throws Exception {
		UserPrincipal principal = new UserPrincipal(1L, "user@example.com", "USER", "ACTIVE");
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null));
		when(memberService.getById(1L)).thenReturn(member(Member.Status.ACTIVE));
		FilterChain chain = Mockito.mock(FilterChain.class);
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		verify(chain).doFilter(request, response);
	}

	@Test
	void inactiveMemberIsBlocked() throws Exception {
		UserPrincipal principal = new UserPrincipal(1L, "user@example.com", "USER", "ACTIVE");
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null));
		when(memberService.getById(1L)).thenReturn(member(Member.Status.SUSPENDED));
		FilterChain chain = Mockito.mock(FilterChain.class);
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, chain);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentAsString()).contains("MEMBER_NOT_ACTIVE");
		verify(chain, never()).doFilter(request, response);
	}

	private Member member(Member.Status status) {
		Member member = Member.createUser("user@example.com", "encoded", "user");
		member.setMemberId(1L);
		member.setStatus(status);
		return member;
	}
}
