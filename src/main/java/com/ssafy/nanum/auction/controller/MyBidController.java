package com.ssafy.nanum.auction.controller;

import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.auction.domain.Bid;
import com.ssafy.nanum.auction.dto.MyBidResponse;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/bids")
public class MyBidController {

	private final AuctionService auctionService;

	public MyBidController(AuctionService auctionService) {
		this.auctionService = auctionService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<MyBidResponse>> listMyBids(
		@AuthMember Long memberId,
		@RequestParam(required = false) Bid.Status status,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(auctionService.getMyBids(memberId, status, page, size));
	}
}
