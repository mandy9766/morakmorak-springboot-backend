package com.ssafy.nanum.trade.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.trade.application.TradeService;
import com.ssafy.nanum.trade.domain.Trade;
import com.ssafy.nanum.trade.dto.MyTradeResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/trades")
public class MyTradeController {

	private final TradeService tradeService;

	public MyTradeController(TradeService tradeService) {
		this.tradeService = tradeService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<MyTradeResponse>> listMyTrades(
		@AuthMember Long memberId,
		@RequestParam(required = false) String role,
		@RequestParam(required = false) Trade.Status status,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(tradeService.getMyTrades(memberId, role, status, page, size));
	}
}
