package com.ssafy.nanum.temperature.controller;

import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.temperature.dto.ThanksMessageResponse;
import com.ssafy.nanum.temperature.dto.TemperatureHistoryResponse;
import com.ssafy.nanum.temperature.service.TemperatureService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me")
public class TemperatureController {

	private final TemperatureService temperatureService;

	public TemperatureController(TemperatureService temperatureService) {
		this.temperatureService = temperatureService;
	}

	@GetMapping("/temperature-histories")
	public ResponseEntity<List<TemperatureHistoryResponse>> listMyTemperatureHistories(@AuthMember Long memberId) {
		return ResponseEntity.ok(temperatureService.listTemperatureHistories(memberId));
	}

	@GetMapping("/thanks-messages")
	public ResponseEntity<List<ThanksMessageResponse>> listMyThanksMessages(@AuthMember Long memberId) {
		return ResponseEntity.ok(temperatureService.listReceivedThanksMessages(memberId));
	}
}
