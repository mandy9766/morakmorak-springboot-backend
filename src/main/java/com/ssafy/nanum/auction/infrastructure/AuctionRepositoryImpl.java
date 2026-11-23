package com.ssafy.nanum.auction.infrastructure;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.auction.domain.AuctionRepository;
import com.ssafy.nanum.auction.domain.Bid;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class AuctionRepositoryImpl implements AuctionRepository {

	private final AuctionMapper auctionMapper;
	private final BidMapper bidMapper;

	public AuctionRepositoryImpl(AuctionMapper auctionMapper, BidMapper bidMapper) {
		this.auctionMapper = auctionMapper;
		this.bidMapper = bidMapper;
	}

	@Override
	public void save(Auction auction) {
		if (auction.isNew()) {
			auctionMapper.insert(auction);
			return;
		}

		switch (auction.getChangeType()) {
			case BID_PLACED -> saveBidPlaced(auction);
			case BUY_NOW -> saveBuyNow(auction);
			case CLOSED -> saveClosed(auction);
			case STATUS_CHANGED -> auctionMapper.updateStatus(auction);
			case NONE -> {
			}
		}
		auction.markChangesPersisted();
	}

	private void saveBidPlaced(Auction auction) {
		Bid bid = auction.getPendingBid();
		bidMapper.insert(bid);
		auction.assignPendingBidId(bid.getBidId());
		if (auction.getPreviousWinningBidId() != null) {
			bidMapper.markOutbid(auction.getPreviousWinningBidId());
		}
		auctionMapper.updateAfterBid(auction);
	}

	private void saveBuyNow(Auction auction) {
		Bid bid = auction.getPendingBid();
		bidMapper.insert(bid);
		auction.assignPendingBidId(bid.getBidId());
		bidMapper.markLost(auction.getAuctionId(), auction.getLostExceptBidId());
		auctionMapper.updateAfterBid(auction);
	}

	private void saveClosed(Auction auction) {
		if (auction.getWinningBidId() != null) {
			bidMapper.markWon(auction.getWinningBidId());
			bidMapper.markLost(auction.getAuctionId(), auction.getWinningBidId());
		}
		auctionMapper.close(auction);
	}

	@Override
	public Optional<Auction> findByIdForUpdate(Long auctionId) {
		Optional<Auction> auction = auctionMapper.findByIdForUpdate(auctionId);
		auction.ifPresent(value -> value.attachWinningBid(bidMapper.findWinningByAuctionForUpdate(auctionId).orElse(null)));
		return auction;
	}

	@Override
	public Optional<Auction> findById(Long auctionId) {
		return auctionMapper.findById(auctionId);
	}

	@Override
	public Optional<Auction> findByPostId(Long postId) {
		return auctionMapper.findByPostId(postId);
	}

	@Override
	public List<Auction> listByPostIds(List<Long> postIds) {
		return auctionMapper.listByPostIds(postIds);
	}

	@Override
	public List<Long> findOpenEndedBefore(java.time.LocalDateTime now) {
		return auctionMapper.findOpenEndedBefore(now);
	}

	@Override
	public List<Bid> listBids(Long auctionId, int limit, int offset) {
		return bidMapper.listByAuction(auctionId, limit, offset);
	}

	@Override
	public long countBids(Long auctionId) {
		return bidMapper.countByAuction(auctionId);
	}

	@Override
	public long countDistinctBidders(Long auctionId) {
		return bidMapper.countDistinctBidders(auctionId);
	}

	@Override
	public List<Long> listDistinctBidderIds(Long auctionId) {
		return bidMapper.listDistinctBidderIds(auctionId);
	}
}
