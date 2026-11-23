package com.ssafy.nanum.donation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 대기열 항목 — 신청자 1명 (F28). 작성자가 선택을 결정할 수 있도록 신청자 프로필을 함께 노출. */
public record ShareApplicantResponse(
	Long applicationId,
	Long memberId,
	String nickname,
	String profileImageUrl,
	BigDecimal temperature,
	String message,
	Long donationGivenCount,
	LocalDateTime appliedAt
) {
}
