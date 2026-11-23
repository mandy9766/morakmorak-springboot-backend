package com.ssafy.nanum.global.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다.", null),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다.", null),
	FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다.", null),
	MEMBER_NOT_ACTIVE(HttpStatus.UNAUTHORIZED, "활성 상태가 아닌 회원입니다.", null),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다.", null),
	EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다.", "email"),
	NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다.", "nickname"),
	POST_NOT_FOUND(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다.", null),
	POST_NOT_EDITABLE(HttpStatus.CONFLICT, "수정할 수 없는 게시글입니다.", null),
	POST_INVALID_STATE(HttpStatus.CONFLICT, "게시글 상태가 올바르지 않습니다.", null),
	DONATION_ALREADY_APPLIED(HttpStatus.CONFLICT, "이미 신청한 나눔글입니다.", null),
	DONATION_SELF_APPLY_FORBIDDEN(HttpStatus.FORBIDDEN, "작성자는 자신의 나눔글에 신청할 수 없습니다.", null),
	DONATION_NOT_DONATION_POST(HttpStatus.CONFLICT, "나눔글이 아닙니다.", null),
	DONATION_POST_NOT_OPEN(HttpStatus.CONFLICT, "신청할 수 없는 상태의 나눔글입니다.", null),
	DONATION_CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "나눔 신청 내역을 찾을 수 없습니다.", null),
	DONATION_CANDIDATE_NOT_WAITING(HttpStatus.CONFLICT, "처리할 수 없는 신청 상태입니다.", null),
	DONATION_ALREADY_SELECTED(HttpStatus.CONFLICT, "이미 신청자가 선택된 나눔글입니다.", null),
	AUCTION_NOT_FOUND(HttpStatus.NOT_FOUND, "경매를 찾을 수 없습니다.", null),
	AUCTION_NOT_OPEN(HttpStatus.CONFLICT, "입찰할 수 없는 경매입니다.", null),
	AUCTION_OWNER_BID_FORBIDDEN(HttpStatus.FORBIDDEN, "판매자는 자신의 경매에 입찰할 수 없습니다.", null),
	AUCTION_HAS_BIDS(HttpStatus.CONFLICT, "입찰이 있는 경매는 수정·삭제할 수 없습니다.", null),
	BID_PRICE_INVALID(HttpStatus.BAD_REQUEST, "입찰 금액이 올바르지 않습니다.", "bidPrice"),
	BUY_NOW_NOT_ALLOWED(HttpStatus.CONFLICT, "즉시구매할 수 없는 경매입니다.", null),
	AUCTION_BID_BUSY(HttpStatus.CONFLICT, "다른 사용자가 입찰을 처리 중입니다. 잠시 후 다시 시도해 주세요.", null),
	TRADE_NOT_FOUND(HttpStatus.NOT_FOUND, "거래를 찾을 수 없습니다.", null),
	TRADE_INVALID_STATE(HttpStatus.CONFLICT, "거래 상태가 올바르지 않습니다.", null),
	THANKS_MESSAGE_DUPLICATED(HttpStatus.CONFLICT, "이미 감사 메시지를 작성한 거래입니다.", null),
	THANKS_MESSAGE_INVALID_STATE(HttpStatus.CONFLICT, "감사 메시지를 작성할 수 없는 거래입니다.", null),
	BID_PAYMENT_FAILED(HttpStatus.PAYMENT_REQUIRED, "입찰 결제 승인에 실패했습니다.", null),
	PAYMENT_AMOUNT_MISMATCH(HttpStatus.CONFLICT, "결제 금액이 입찰 금액과 일치하지 않습니다.", null),
	PAYMENT_ALREADY_SETTLED(HttpStatus.CONFLICT, "이미 정산이 완료된 거래입니다.", null),
	PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "결제 내역을 찾을 수 없습니다.", null),
	PAYMENT_INVALID_STATE(HttpStatus.CONFLICT, "결제 상태가 올바르지 않습니다.", null),
	INSUFFICIENT_BALANCE(HttpStatus.CONFLICT, "포인트 잔액이 부족합니다.", null),
	WALLET_NOT_FOUND(HttpStatus.NOT_FOUND, "지갑을 찾을 수 없습니다.", null),
	CHARGE_FAILED(HttpStatus.PAYMENT_REQUIRED, "포인트 충전에 실패했습니다.", null),
	CHARGE_NOT_FOUND(HttpStatus.NOT_FOUND, "충전 주문을 찾을 수 없습니다.", null),
	CHARGE_AMOUNT_MISMATCH(HttpStatus.CONFLICT, "충전 금액이 주문 금액과 일치하지 않습니다.", null),
	CHARGE_INVALID_STATE(HttpStatus.CONFLICT, "충전 주문 상태가 올바르지 않습니다.", null),
	CHARGE_PENDING(HttpStatus.CONFLICT, "결제 승인 결과를 확인 중입니다. 잠시 후 다시 확인해 주세요.", null),
	CHAT_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "채팅방을 찾을 수 없습니다.", null),
	CHAT_ROOM_CLOSED(HttpStatus.CONFLICT, "종료된 채팅방입니다.", null),
	FAVORITE_DUPLICATED(HttpStatus.CONFLICT, "이미 찜한 게시글입니다.", null),
	AI_SUGGESTION_FAILED(HttpStatus.BAD_GATEWAY, "AI 추천 생성에 실패했습니다. 잠시 후 다시 시도하거나 직접 입력해 주세요.", null),
	AI_IMAGE_REQUIRED(HttpStatus.BAD_REQUEST, "상품 사진을 1장 이상 첨부해 주세요.", "images"),
	AI_IMAGE_TOO_MANY(HttpStatus.BAD_REQUEST, "사진은 최대 5장까지 분석할 수 있습니다.", "images"),
	AI_IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST, "사진은 한 장당 5MB 이하만 분석할 수 있습니다.", "images"),
	INVALID_IMAGE_TYPE(HttpStatus.BAD_REQUEST, "이미지는 PNG, JPG, WEBP 형식만 첨부할 수 있습니다.", "images"),
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다.", null),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.", null);

	private final HttpStatus status;
	private final String message;
	private final String field;

	ErrorCode(HttpStatus status, String message, String field) {
		this.status = status;
		this.message = message;
		this.field = field;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getMessage() {
		return message;
	}

	public String getField() {
		return field;
	}
}
