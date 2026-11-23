package com.ssafy.nanum.auction.domain;

import java.util.List;
import java.util.Optional;

public interface AuctionRepository {

	void save(Auction auction);

	Optional<Auction> findByIdForUpdate(Long auctionId);

	Optional<Auction> findById(Long auctionId);

	Optional<Auction> findByPostId(Long postId);

	List<Auction> listByPostIds(List<Long> postIds);

	List<Long> findOpenEndedBefore(java.time.LocalDateTime now);

	List<Bid> listBids(Long auctionId, int limit, int offset);

	long countBids(Long auctionId);

	long countDistinctBidders(Long auctionId);

	List<Long> listDistinctBidderIds(Long auctionId);
}
