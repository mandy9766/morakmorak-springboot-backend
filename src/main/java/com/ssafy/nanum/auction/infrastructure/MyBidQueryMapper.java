package com.ssafy.nanum.auction.infrastructure;

import com.ssafy.nanum.auction.domain.Bid;
import com.ssafy.nanum.auction.dto.MyBidResponse;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface MyBidQueryMapper {

	List<MyBidResponse> listByMember(
		@Param("memberId") Long memberId,
		@Param("status") Bid.Status status,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByMember(
		@Param("memberId") Long memberId,
		@Param("status") Bid.Status status
	);
}
