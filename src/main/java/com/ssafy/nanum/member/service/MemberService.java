package com.ssafy.nanum.member.service;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.repository.MemberMapper;
import com.ssafy.nanum.wallet.service.WalletService;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MemberService {

	private final MemberMapper memberMapper;
	private final PasswordEncoder passwordEncoder;
	private final WalletService walletService;

	public MemberService(MemberMapper memberMapper, PasswordEncoder passwordEncoder, WalletService walletService) {
		this.memberMapper = memberMapper;
		this.passwordEncoder = passwordEncoder;
		this.walletService = walletService;
	}

	@Transactional
	public Member create(String email, String encodedPassword, String nickname) {
		if (memberMapper.existsByEmail(email)) {
			throw new BusinessException(ErrorCode.EMAIL_DUPLICATED);
		}
		if (memberMapper.existsByNickname(nickname)) {
			throw new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
		}

		Member member = Member.createUser(email, encodedPassword, nickname);
		memberMapper.insert(member);
		walletService.createWallet(member.getMemberId());
		return member;
	}

	public Optional<Member> findByEmail(String email) {
		return memberMapper.findByEmail(email);
	}

	@Transactional
	public Member authenticate(String email, String rawPassword) {
		Member member = memberMapper.findByEmail(email)
			.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
		if (!passwordEncoder.matches(rawPassword, member.getPassword())) {
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		if (!member.isActive()) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_ACTIVE);
		}

		ensureUpdated(memberMapper.updateLastLoginAt(member.getMemberId()));
		return member;
	}

	public Optional<Member> findById(Long memberId) {
		return memberMapper.findById(memberId);
	}

	public Member getById(Long memberId) {
		return findById(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
	}

	// 다른 컨텍스트가 회원 목록을 1회 IN 조회로 보강할 때 사용 (N+1 방지, CLAUDE.md §12)
	public List<Member> listByIds(Collection<Long> memberIds) {
		if (memberIds == null || memberIds.isEmpty()) {
			return List.of();
		}
		return memberMapper.listByIds(memberIds);
	}

	public Member getActiveById(Long memberId) {
		Member member = getById(memberId);
		if (!member.isActive()) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_ACTIVE);
		}
		return member;
	}

	public boolean existsByEmail(String email) {
		return memberMapper.existsByEmail(email);
	}

	public boolean existsByNickname(String nickname) {
		return memberMapper.existsByNickname(nickname);
	}

	@Transactional
	public Member updateProfile(Long memberId, String nickname, String profileImageUrl) {
		Member member = getById(memberId);
		String nextNickname = StringUtils.hasText(nickname) ? nickname : member.getNickname();
		String nextProfileImageUrl = StringUtils.hasText(profileImageUrl) ? profileImageUrl : member.getProfileImageUrl();
		if (!Objects.equals(member.getNickname(), nextNickname) && memberMapper.existsByNickname(nextNickname)) {
			throw new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
		}

		memberMapper.updateProfile(memberId, nextNickname, nextProfileImageUrl);
		return getById(memberId);
	}

	@Transactional
	public Member updateStatus(Long memberId, Member.Status status) {
		ensureUpdated(memberMapper.updateStatus(memberId, status));
		return getById(memberId);
	}

	@Transactional
	public void withdraw(Long memberId) {
		ensureUpdated(memberMapper.updateStatus(memberId, Member.Status.WITHDRAWN));
	}

	@Transactional
	public void updateLastLoginAt(Long memberId) {
		ensureUpdated(memberMapper.updateLastLoginAt(memberId));
	}

	@Transactional
	public void increaseTemperature(Long memberId, BigDecimal delta) {
		ensureUpdated(memberMapper.increaseTemperature(memberId, delta));
	}

	private void ensureUpdated(int updatedRows) {
		if (updatedRows == 0) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
		}
	}
}
