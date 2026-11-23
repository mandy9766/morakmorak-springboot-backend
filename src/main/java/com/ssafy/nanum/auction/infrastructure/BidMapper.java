package com.ssafy.nanum.auction.infrastructure;

import com.ssafy.nanum.auction.domain.Bid;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface BidMapper {

	int insert(Bid bid);

	int markOutbid(@Param("bidId") Long bidId);

	int markLost(@Param("auctionId") Long auctionId, @Param("exceptBidId") Long exceptBidId);

	int markWon(@Param("bidId") Long bidId);

	Optional<Bid> findWinningByAuction(@Param("auctionId") Long auctionId);

	Optional<Bid> findWinningByAuctionForUpdate(@Param("auctionId") Long auctionId);

	List<Bid> listByAuction(
		@Param("auctionId") Long auctionId,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByAuction(@Param("auctionId") Long auctionId);

	long countDistinctBidders(@Param("auctionId") Long auctionId);

	List<Long> listDistinctBidderIds(@Param("auctionId") Long auctionId);
}
