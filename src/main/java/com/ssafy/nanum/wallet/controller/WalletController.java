package com.ssafy.nanum.wallet.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.wallet.dto.ChargeConfirmRequest;
import com.ssafy.nanum.wallet.dto.ChargeReadyRequest;
import com.ssafy.nanum.wallet.dto.ChargeReadyResponse;
import com.ssafy.nanum.wallet.dto.ChargeRequest;
import com.ssafy.nanum.wallet.dto.PointLedgerResponse;
import com.ssafy.nanum.wallet.dto.WalletBalanceResponse;
import com.ssafy.nanum.wallet.service.WalletChargeService;
import com.ssafy.nanum.wallet.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

	private final WalletService walletService;
	private final WalletChargeService walletChargeService;

	public WalletController(WalletService walletService, WalletChargeService walletChargeService) {
		this.walletService = walletService;
		this.walletChargeService = walletChargeService;
	}

	@PostMapping("/charge")
	public ResponseEntity<WalletBalanceResponse> charge(
		@AuthMember Long memberId,
		@Valid @RequestBody ChargeRequest request
	) {
		return ResponseEntity.ok(walletChargeService.chargeImmediately(memberId, request.amount(), request.pgPaymentKey()));
	}

	@PostMapping("/charges")
	public ResponseEntity<ChargeReadyResponse> prepareCharge(
		@AuthMember Long memberId,
		@Valid @RequestBody ChargeReadyRequest request
	) {
		return ResponseEntity.ok(walletChargeService.prepare(memberId, request.amount()));
	}

	@PostMapping("/charges/confirm")
	public ResponseEntity<WalletBalanceResponse> confirmCharge(
		@AuthMember Long memberId,
		@Valid @RequestBody ChargeConfirmRequest request
	) {
		return ResponseEntity.ok(walletChargeService.confirm(memberId, request));
	}

	@GetMapping("/me")
	public ResponseEntity<WalletBalanceResponse> getMyWallet(@AuthMember Long memberId) {
		return ResponseEntity.ok(walletService.getBalance(memberId));
	}

	@GetMapping("/me/ledger")
	public ResponseEntity<PageResponse<PointLedgerResponse>> listMyLedger(
		@AuthMember Long memberId,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(walletService.listLedger(memberId, page, size));
	}
}
