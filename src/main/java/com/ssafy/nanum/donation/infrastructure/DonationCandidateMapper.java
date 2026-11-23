package com.ssafy.nanum.donation.infrastructure;

import com.ssafy.nanum.donation.domain.DonationCandidate;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface DonationCandidateMapper {

	void insert(DonationCandidate candidate);

	/** 후보 전체를 created_at 순으로 조회 (보드 재구성용). */
	List<DonationCandidate> listByPost(@Param("postId") Long postId);

	/** WAITING 후보만 신청 순서대로 조회 (대기열 F28). */
	List<DonationCandidate> listWaitingByPost(@Param("postId") Long postId);

	/** 후보 전체를 FOR UPDATE 로 잠그고 조회 (신청자 선택 직렬화). */
	List<DonationCandidate> listByPostForUpdate(@Param("postId") Long postId);

	void updateStatus(DonationCandidate candidate);
}
