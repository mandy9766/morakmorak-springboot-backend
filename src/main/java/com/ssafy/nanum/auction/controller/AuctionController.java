package com.ssafy.nanum.auction.controller;

import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.auction.dto.BidConfirmResponse;
import com.ssafy.nanum.auction.dto.BidHistoryResponse;
import com.ssafy.nanum.auction.dto.BidPaymentRequest;
import com.ssafy.nanum.auction.dto.BuyNowConfirmResponse;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auctions")
public class AuctionController {

	private final AuctionService auctionService;

	public AuctionController(AuctionService auctionService) {
		this.auctionService = auctionService;
	}

	@PostMapping("/{auctionId}/bids")
	public ResponseEntity<BidConfirmResponse> requestBid(
		@AuthMember Long memberId,
		@PathVariable Long auctionId,
		@Valid @RequestBody BidPaymentRequest request
	) {
		return ResponseEntity.ok(auctionService.placeBid(auctionId, memberId, request.bidPrice()));
	}

	@GetMapping("/{auctionId}/bids")
	public ResponseEntity<PageResponse<BidHistoryResponse>> listBids(
		@PathVariable Long auctionId,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "10") int size
	) {
		return ResponseEntity.ok(auctionService.getBidHistory(auctionId, page, size));
	}

	@PostMapping("/{auctionId}/buy-now")
	public ResponseEntity<BuyNowConfirmResponse> requestBuyNow(
		@AuthMember Long memberId,
		@PathVariable Long auctionId
	) {
		return ResponseEntity.ok(auctionService.buyNow(auctionId, memberId));
	}
}
