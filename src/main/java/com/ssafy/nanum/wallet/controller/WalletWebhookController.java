package com.ssafy.nanum.wallet.controller;

import com.ssafy.nanum.wallet.dto.TossWebhookRequest;
import com.ssafy.nanum.wallet.service.WalletChargeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/webhooks")
public class WalletWebhookController {

	private final WalletChargeService walletChargeService;

	public WalletWebhookController(WalletChargeService walletChargeService) {
		this.walletChargeService = walletChargeService;
	}

	@PostMapping("/toss")
	public ResponseEntity<Void> handleTossWebhook(@RequestBody TossWebhookRequest request) {
		walletChargeService.handleTossWebhook(request);
		return ResponseEntity.ok().build();
	}
}
