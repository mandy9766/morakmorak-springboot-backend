package com.ssafy.nanum.member.controller;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.global.storage.FileStorage;
import com.ssafy.nanum.global.storage.StoredFile;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.dto.MyPageResponse;
import com.ssafy.nanum.member.dto.TradeSummaryResponse;
import com.ssafy.nanum.member.dto.UpdateProfileResponse;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.trade.application.TradeService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/members")
public class MemberController {

	private static final String PROFILE_IMAGE_DIRECTORY = "profiles";

	private final MemberService memberService;
	private final TradeService tradeService;
	private final FileStorage fileStorage;

	public MemberController(MemberService memberService, TradeService tradeService, FileStorage fileStorage) {
		this.memberService = memberService;
		this.tradeService = tradeService;
		this.fileStorage = fileStorage;
	}

	@GetMapping("/me")
	public ResponseEntity<MyPageResponse> getMe(@AuthMember Long memberId) {
		Member member = memberService.getActiveById(memberId);
		TradeSummaryResponse tradeSummary = tradeService.getMyTradeSummary(memberId);
		return ResponseEntity.ok(MyPageResponse.from(member, tradeSummary));
	}

	@PatchMapping(value = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<UpdateProfileResponse> updateMe(
		@AuthMember Long memberId,
		@RequestParam(required = false) String nickname,
		@RequestPart(required = false) MultipartFile profileImage
	) {
		String normalizedNickname = normalizeNickname(nickname);
		String profileImageUrl = storeProfileImage(profileImage);
		Member member = memberService.updateProfile(memberId, normalizedNickname, profileImageUrl);
		return ResponseEntity.ok(UpdateProfileResponse.from(member));
	}

	@DeleteMapping("/me")
	public ResponseEntity<Void> withdraw(@AuthMember Long memberId) {
		memberService.withdraw(memberId);
		return ResponseEntity.noContent().build();
	}

	private String normalizeNickname(String nickname) {
		if (nickname == null) {
			return null;
		}
		String normalized = nickname.trim();
		if (!StringUtils.hasText(normalized)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "닉네임은 비어 있을 수 없습니다.", "nickname");
		}
		if (normalized.length() > 50) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "닉네임은 50자 이하여야 합니다.", "nickname");
		}
		return normalized;
	}

	private String storeProfileImage(MultipartFile profileImage) {
		if (profileImage == null || profileImage.isEmpty()) {
			return null;
		}
		StoredFile storedFile = fileStorage.store(profileImage, PROFILE_IMAGE_DIRECTORY);
		return storedFile.url();
	}
}
