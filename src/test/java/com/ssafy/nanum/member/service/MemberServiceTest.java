package com.ssafy.nanum.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.repository.MemberMapper;
import com.ssafy.nanum.wallet.service.WalletService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.password.PasswordEncoder;

class MemberServiceTest {

	private MemberMapper memberMapper;
	private PasswordEncoder passwordEncoder;
	private WalletService walletService;
	private MemberService memberService;

	@BeforeEach
	void setUp() {
		memberMapper = Mockito.mock(MemberMapper.class);
		passwordEncoder = Mockito.mock(PasswordEncoder.class);
		walletService = Mockito.mock(WalletService.class);
		memberService = new MemberService(memberMapper, passwordEncoder, walletService);
	}

	@Test
	void createInsertsUserWhenEmailAndNicknameAreUnique() {
		when(memberMapper.existsByEmail("user@example.com")).thenReturn(false);
		when(memberMapper.existsByNickname("user")).thenReturn(false);
		doAnswer(invocation -> {
			Member inserted = invocation.getArgument(0);
			inserted.setMemberId(1L);
			return 1;
		}).when(memberMapper).insert(any());

		Member member = memberService.create("user@example.com", "encoded", "user");

		assertThat(member.getEmail()).isEqualTo("user@example.com");
		assertThat(member.getPassword()).isEqualTo("encoded");
		assertThat(member.getRole()).isEqualTo(Member.Role.USER);
		assertThat(member.getStatus()).isEqualTo(Member.Status.ACTIVE);
		verify(memberMapper).insert(member);
		verify(walletService).createWallet(1L);
	}

	@Test
	void createRejectsDuplicatedEmail() {
		when(memberMapper.existsByEmail("user@example.com")).thenReturn(true);

		assertThatThrownBy(() -> memberService.create("user@example.com", "encoded", "user"))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.EMAIL_DUPLICATED);

		verify(memberMapper, never()).insert(any());
		verify(walletService, never()).createWallet(any());
	}

	@Test
	void updateProfileKeepsExistingValuesWhenInputIsEmpty() {
		Member member = member(1L, "old", "old-url", Member.Status.ACTIVE);
		when(memberMapper.findById(1L)).thenReturn(Optional.of(member));

		memberService.updateProfile(1L, null, null);

		verify(memberMapper).updateProfile(1L, "old", "old-url");
	}

	@Test
	void updateProfileRejectsDuplicatedNickname() {
		Member member = member(1L, "old", "old-url", Member.Status.ACTIVE);
		when(memberMapper.findById(1L)).thenReturn(Optional.of(member));
		when(memberMapper.existsByNickname("new")).thenReturn(true);

		assertThatThrownBy(() -> memberService.updateProfile(1L, "new", null))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.NICKNAME_DUPLICATED);
	}

	@Test
	void getActiveByIdRejectsSuspendedMember() {
		when(memberMapper.findById(1L)).thenReturn(Optional.of(member(1L, "user", null, Member.Status.SUSPENDED)));

		assertThatThrownBy(() -> memberService.getActiveById(1L))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.MEMBER_NOT_ACTIVE);
	}

	@Test
	void authenticateUpdatesLastLoginAtWhenCredentialsAreValid() {
		Member member = member(1L, "user", null, Member.Status.ACTIVE);
		when(memberMapper.findByEmail("user@example.com")).thenReturn(Optional.of(member));
		when(passwordEncoder.matches("password123", "encoded")).thenReturn(true);
		when(memberMapper.updateLastLoginAt(1L)).thenReturn(1);

		Member authenticated = memberService.authenticate("user@example.com", "password123");

		assertThat(authenticated).isSameAs(member);
		verify(memberMapper).updateLastLoginAt(1L);
	}

	@Test
	void authenticateRejectsInvalidPassword() {
		Member member = member(1L, "user", null, Member.Status.ACTIVE);
		when(memberMapper.findByEmail("user@example.com")).thenReturn(Optional.of(member));
		when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

		assertThatThrownBy(() -> memberService.authenticate("user@example.com", "wrong"))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.INVALID_CREDENTIALS);

		verify(memberMapper, never()).updateLastLoginAt(1L);
	}

	@Test
	void authenticateRejectsInactiveMember() {
		Member member = member(1L, "user", null, Member.Status.SUSPENDED);
		when(memberMapper.findByEmail("user@example.com")).thenReturn(Optional.of(member));
		when(passwordEncoder.matches("password123", "encoded")).thenReturn(true);

		assertThatThrownBy(() -> memberService.authenticate("user@example.com", "password123"))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.MEMBER_NOT_ACTIVE);

		verify(memberMapper, never()).updateLastLoginAt(1L);
	}

	@Test
	void withdrawUpdatesStatusToWithdrawn() {
		when(memberMapper.updateStatus(1L, Member.Status.WITHDRAWN)).thenReturn(1);

		memberService.withdraw(1L);

		ArgumentCaptor<Member.Status> statusCaptor = ArgumentCaptor.forClass(Member.Status.class);
		verify(memberMapper).updateStatus(Mockito.eq(1L), statusCaptor.capture());
		assertThat(statusCaptor.getValue()).isEqualTo(Member.Status.WITHDRAWN);
	}

	private Member member(Long memberId, String nickname, String profileImageUrl, Member.Status status) {
		Member member = Member.createUser("user@example.com", "encoded", nickname);
		member.setMemberId(memberId);
		member.setProfileImageUrl(profileImageUrl);
		member.setStatus(status);
		return member;
	}
}
