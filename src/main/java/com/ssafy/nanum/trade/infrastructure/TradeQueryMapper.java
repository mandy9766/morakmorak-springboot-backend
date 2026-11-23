package com.ssafy.nanum.trade.infrastructure;

import com.ssafy.nanum.trade.domain.Trade;
import com.ssafy.nanum.member.dto.TradeSummaryResponse;
import com.ssafy.nanum.trade.dto.GivenDonationCountResponse;
import com.ssafy.nanum.trade.dto.MyTradeResponse;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface TradeQueryMapper {

	Optional<Long> findTradeIdByPostId(@Param("postId") Long postId);

	Optional<Long> findActiveChatRoomIdByPostIdAndMemberId(
		@Param("postId") Long postId,
		@Param("memberId") Long memberId
	);

	List<MyTradeResponse> listByMember(
		@Param("memberId") Long memberId,
		@Param("role") String role,
		@Param("status") Trade.Status status,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByMember(
		@Param("memberId") Long memberId,
		@Param("role") String role,
		@Param("status") Trade.Status status
	);

	TradeSummaryResponse summarizeByMember(@Param("memberId") Long memberId);

	List<GivenDonationCountResponse> countGivenDonationsByMemberIds(@Param("memberIds") List<Long> memberIds);
}
