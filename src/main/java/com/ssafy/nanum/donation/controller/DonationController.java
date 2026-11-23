package com.ssafy.nanum.donation.controller;

import com.ssafy.nanum.donation.application.DonationService;
import com.ssafy.nanum.donation.dto.ShareApplicantResponse;
import com.ssafy.nanum.donation.dto.ShareApplicationRequest;
import com.ssafy.nanum.donation.dto.ShareApplicationResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/posts/{postId}")
public class DonationController {

	private final DonationService donationService;

	public DonationController(DonationService donationService) {
		this.donationService = donationService;
	}

	@PostMapping("/share-applications")
	public ResponseEntity<ShareApplicationResponse> apply(
		@AuthMember Long memberId,
		@PathVariable Long postId,
		@RequestBody(required = false) @Valid ShareApplicationRequest request
	) {
		String message = request == null ? null : request.message();
		Long applicationId = donationService.apply(postId, memberId, message);
		return ResponseEntity
			.created(URI.create("/api/posts/" + postId + "/share-applications/" + applicationId))
			.body(ShareApplicationResponse.of(applicationId));
	}

	@GetMapping("/share-applications")
	public ResponseEntity<List<ShareApplicantResponse>> list(
		@AuthMember Long memberId,
		@PathVariable Long postId
	) {
		return ResponseEntity.ok(donationService.getWaitingApplicants(postId, memberId));
	}

	@PostMapping("/share-applications/{applicationId}/select")
	public ResponseEntity<Void> select(
		@AuthMember Long memberId,
		@PathVariable Long postId,
		@PathVariable Long applicationId
	) {
		donationService.select(postId, applicationId, memberId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/share/complete")
	public ResponseEntity<Void> complete(
		@AuthMember Long memberId,
		@PathVariable Long postId
	) {
		donationService.complete(postId, memberId);
		return ResponseEntity.noContent().build();
	}
}
