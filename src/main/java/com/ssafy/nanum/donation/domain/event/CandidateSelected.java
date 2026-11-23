package com.ssafy.nanum.donation.domain.event;

/**
 * 나눔자가 신청자를 선택했을 때 발행. 과거형 (DDD §8).
 * AFTER_COMMIT 후속(알림 DONATION_SELECTED·채팅 시스템 메시지)은 구독자(전성환)가 처리한다.
 */
public record CandidateSelected(Long postId, Long candidateId, Long selectedMemberId) {
}
