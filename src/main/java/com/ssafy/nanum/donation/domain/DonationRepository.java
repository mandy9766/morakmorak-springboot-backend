package com.ssafy.nanum.donation.domain;

/**
 * 나눔 애그리거트 리포지토리(도메인 인터페이스). 구현은 infrastructure 가 MyBatis Mapper 로 제공한다.
 * application 서비스는 이 인터페이스만 사용하고 Mapper 를 직접 호출하지 않는다 (CLAUDE.md §10).
 */
public interface DonationRepository {

	/** 후보 전체로 보드 재구성 (조회용, 락 없음). */
	DonationBoard findByPostId(Long postId);

	/** 대기열 조회용 — WAITING 후보만 신청 순서대로 (F28). */
	java.util.List<DonationCandidate> listWaitingByPost(Long postId);

	/** 신청자 선택 동시성 직렬화 — 후보군을 FOR UPDATE 로 잠그고 재구성 (DDD §9.3). */
	DonationBoard findByPostIdForUpdate(Long postId);

	/** 보드에 누적된 신규/변경 후보를 영속화한다. */
	void save(DonationBoard board);
}
