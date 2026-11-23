package com.ssafy.nanum.donation.controller;

import com.ssafy.nanum.donation.application.DonationService;
import com.ssafy.nanum.donation.dto.MyDonationResponse;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/share-applications")
public class MyDonationController {

	private final DonationService donationService;

	public MyDonationController(DonationService donationService) {
		this.donationService = donationService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<MyDonationResponse>> listMyApplications(
		@AuthMember Long memberId,
		@RequestParam(required = false) String status,
		@RequestParam(required = false) Long postId,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(donationService.getMyApplications(memberId, status, postId, page, size));
	}
}
