package com.ssafy.nanum.donation.domain.event;

/** 나눔 신청이 접수되었을 때 발행. 과거형 (DDD §8). */
public record CandidateApplied(Long postId, Long ownerId, Long memberId) {
}
