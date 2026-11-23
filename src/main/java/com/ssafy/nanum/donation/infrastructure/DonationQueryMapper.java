package com.ssafy.nanum.donation.infrastructure;

import com.ssafy.nanum.donation.dto.MyDonationResponse;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface DonationQueryMapper {

	List<MyDonationResponse> listByApplicant(
		@Param("memberId") Long memberId,
		@Param("status") String status,
		@Param("postId") Long postId,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByApplicant(
		@Param("memberId") Long memberId,
		@Param("status") String status,
		@Param("postId") Long postId
	);
}
