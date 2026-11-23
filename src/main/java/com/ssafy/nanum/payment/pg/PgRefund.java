package com.ssafy.nanum.payment.pg;

public record PgRefund(
	boolean refunded,
	String refundKey
) {
}
