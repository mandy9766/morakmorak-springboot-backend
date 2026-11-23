package com.ssafy.nanum.donation.dto;

/** 나눔 신청 결과 — 생성된 신청(후보) 식별자. */
public record ShareApplicationResponse(Long applicationId) {

	public static ShareApplicationResponse of(Long applicationId) {
		return new ShareApplicationResponse(applicationId);
	}
}
