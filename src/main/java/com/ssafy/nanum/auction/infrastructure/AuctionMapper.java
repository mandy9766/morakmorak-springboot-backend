package com.ssafy.nanum.auction.infrastructure;

import com.ssafy.nanum.auction.domain.Auction;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface AuctionMapper {

	int insert(Auction auction);

	Optional<Auction> findByIdForUpdate(Long auctionId);

	Optional<Auction> findById(@Param("auctionId") Long auctionId);

	Optional<Auction> findByPostId(Long postId);

	List<Auction> listByPostIds(@Param("postIds") List<Long> postIds);

	List<Long> findOpenEndedBefore(@Param("now") LocalDateTime now);

	int updateAfterBid(Auction auction);

	int close(Auction auction);

	int updateStatus(Auction auction);
}
