package com.ssafy.nanum.payment.controller;

import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.payment.application.PaymentService;
import com.ssafy.nanum.payment.application.dto.MyPaymentResponse;
import com.ssafy.nanum.payment.domain.Payment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@GetMapping
	public ResponseEntity<PageResponse<MyPaymentResponse>> listMyPayments(
		@AuthMember Long memberId,
		@RequestParam(required = false) String role,
		@RequestParam(required = false) Payment.Status status,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(paymentService.getMyPayments(memberId, role, status, page, size));
	}
}
