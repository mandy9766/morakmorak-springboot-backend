package com.ssafy.nanum.notification.domain;

import java.time.LocalDateTime;

public class Notification {

	private Long notificationId;
	private Long memberId;
	private Type type;
	private String title;
	private String content;
	private Long targetPostId;
	private Long targetTradeId;
	private Long targetChatRoomId;
	private String targetUrl;
	private Boolean read;
	private LocalDateTime readAt;
	private LocalDateTime createdAt;

	public Notification() {
	}

	public static Notification donationSelected(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.DONATION_SELECTED;
		notification.title = "나눔 신청이 선택되었어요.";
		notification.content = "나눔 거래가 시작되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification donationApplied(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.DONATION_APPLIED;
		notification.title = "새 나눔 신청이 도착했어요.";
		notification.content = "내 나눔 글에 새로운 신청자가 있어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId + "/applicants";
		notification.read = false;
		return notification;
	}

	public static Notification bidPlaced(Long memberId, Long postId, Long bidPrice) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.BID_PLACED;
		notification.title = "새 입찰이 들어왔어요.";
		notification.content = bidPrice == null
			? "내 경매 글에 새로운 입찰이 등록됐어요."
			: String.format("%,d원 입찰이 등록됐어요.", bidPrice);
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId + "/auction";
		notification.read = false;
		return notification;
	}

	public static Notification bidOutbid(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.BID_OUTBID;
		notification.title = "입찰이 밀렸어요.";
		notification.content = "더 높은 입찰이 등록되어 입찰금이 환불 처리되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification buyNowConfirmed(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.BUY_NOW_CONFIRMED;
		notification.title = "즉시구매가 확정되었어요.";
		notification.content = "경매 거래가 즉시구매로 시작되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification auctionWon(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.AUCTION_WON;
		notification.title = "경매에 낙찰되었어요.";
		notification.content = "낙찰 거래가 시작되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification paymentCompleted(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.PAYMENT_COMPLETED;
		notification.title = "구매가 확정되었어요.";
		notification.content = "거래 결제가 완료되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification settlementCompleted(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.SETTLEMENT_COMPLETED;
		notification.title = "정산이 완료되었어요.";
		notification.content = "구매 확정으로 판매자 정산이 완료되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification tradeCanceled(Long memberId, Long postId) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.TRADE_CANCELED;
		notification.title = "거래가 취소되었어요.";
		notification.content = "거래 취소 처리가 완료되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId;
		notification.read = false;
		return notification;
	}

	public static Notification thanksMessageReceived(Long memberId, Long tradeId, String preview) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.THANKS_MESSAGE_RECEIVED;
		notification.title = "감사 메시지를 받았어요.";
		notification.content = preview;
		notification.targetTradeId = tradeId;
		notification.targetUrl = "/me/thanks-messages";
		notification.read = false;
		return notification;
	}

	public static Notification chatNewMessage(Long memberId, Long chatRoomId, String preview) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.CHAT_NEW_MESSAGE;
		notification.title = "새 채팅 메시지가 도착했어요.";
		notification.content = preview;
		notification.targetChatRoomId = chatRoomId;
		notification.targetUrl = "/chats/" + chatRoomId;
		notification.read = false;
		return notification;
	}

	public static Notification reportProcessed(Long memberId, Long reportId, boolean accepted) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.REPORT_PROCESSED;
		notification.title = "신고 처리가 완료되었어요.";
		notification.content = accepted ? "신고가 접수되어 조치되었어요." : "신고 검토가 완료되었어요.";
		notification.targetUrl = "/me";
		notification.read = false;
		return notification;
	}

	public static Notification auctionExtended(Long memberId, Long postId, LocalDateTime newEndAt) {
		Notification notification = new Notification();
		notification.memberId = memberId;
		notification.type = Type.AUCTION_EXTENDED;
		notification.title = "경매 마감이 연장되었어요.";
		notification.content = "마감 임박 입찰로 경매가 " + newEndAt + "까지 연장되었어요.";
		notification.targetPostId = postId;
		notification.targetUrl = "/posts/" + postId + "/auction";
		notification.read = false;
		return notification;
	}

	public Long getNotificationId() {
		return notificationId;
	}

	public void setNotificationId(Long notificationId) {
		this.notificationId = notificationId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Type getType() {
		return type;
	}

	public void setType(Type type) {
		this.type = type;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public Long getTargetPostId() {
		return targetPostId;
	}

	public void setTargetPostId(Long targetPostId) {
		this.targetPostId = targetPostId;
	}

	public Long getTargetTradeId() {
		return targetTradeId;
	}

	public void setTargetTradeId(Long targetTradeId) {
		this.targetTradeId = targetTradeId;
	}

	public Long getTargetChatRoomId() {
		return targetChatRoomId;
	}

	public void setTargetChatRoomId(Long targetChatRoomId) {
		this.targetChatRoomId = targetChatRoomId;
	}

	public String getTargetUrl() {
		return targetUrl;
	}

	public void setTargetUrl(String targetUrl) {
		this.targetUrl = targetUrl;
	}

	public Boolean getRead() {
		return read;
	}

	public void setRead(Boolean read) {
		this.read = read;
	}

	public LocalDateTime getReadAt() {
		return readAt;
	}

	public void setReadAt(LocalDateTime readAt) {
		this.readAt = readAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public enum Type {
		DONATION_SELECTED,
		DONATION_APPLIED,
		BID_PLACED,
		BID_OUTBID,
		AUCTION_WON,
		BUY_NOW_CONFIRMED,
		PAYMENT_COMPLETED,
		SETTLEMENT_COMPLETED,
		TRADE_CANCELED,
		THANKS_MESSAGE_RECEIVED,
		CHAT_NEW_MESSAGE,
		REPORT_PROCESSED,
		AUCTION_EXTENDED
	}
}
