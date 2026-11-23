package com.ssafy.nanum.trade.controller;

import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.temperature.dto.ThanksMessageRequest;
import com.ssafy.nanum.trade.application.TradeService;
import com.ssafy.nanum.trade.dto.TradeCancelRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trades")
public class TradeController {

	private final TradeService tradeService;

	public TradeController(TradeService tradeService) {
		this.tradeService = tradeService;
	}

	@PatchMapping("/{tradeId}/complete")
	public ResponseEntity<Void> completeAuctionTrade(@AuthMember Long memberId, @PathVariable Long tradeId) {
		tradeService.completeAuctionTrade(tradeId, memberId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{tradeId}/cancel")
	public ResponseEntity<Void> cancel(
		@AuthMember Long memberId,
		@PathVariable Long tradeId,
		@Valid @RequestBody TradeCancelRequest request
	) {
		tradeService.cancel(tradeId, memberId, request.toCancellation());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{tradeId}/thanks")
	public ResponseEntity<Void> sendThanksMessage(
		@AuthMember Long memberId,
		@PathVariable Long tradeId,
		@Valid @RequestBody ThanksMessageRequest request
	) {
		tradeService.sendThanksMessage(tradeId, memberId, request.content());
		return ResponseEntity.noContent().build();
	}
}
