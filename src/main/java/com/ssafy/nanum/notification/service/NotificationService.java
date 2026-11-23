package com.ssafy.nanum.notification.service;

import com.ssafy.nanum.notification.domain.Notification;
import com.ssafy.nanum.notification.dto.NotificationResponse;
import com.ssafy.nanum.notification.repository.NotificationMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationService {

	private final NotificationMapper notificationMapper;
	private final SimpMessagingTemplate messagingTemplate;

	public NotificationService(NotificationMapper notificationMapper, SimpMessagingTemplate messagingTemplate) {
		this.notificationMapper = notificationMapper;
		this.messagingTemplate = messagingTemplate;
	}

	public List<NotificationResponse> list(Long memberId, Long cursor, int size) {
		int boundedSize = Math.max(1, Math.min(size, 50));
		return notificationMapper.listByMember(memberId, cursor, boundedSize).stream()
			.map(NotificationResponse::from)
			.toList();
	}

	public long unreadCount(Long memberId) {
		return notificationMapper.unreadCount(memberId);
	}

	@Transactional
	public void markRead(Long memberId, Long notificationId) {
		notificationMapper.markRead(notificationId, memberId);
	}

	@Transactional
	public void markAllRead(Long memberId) {
		notificationMapper.markAllRead(memberId);
	}

	@Transactional
	public void notifyDonationSelected(Long memberId, Long postId) {
		create(Notification.donationSelected(memberId, postId));
	}

	@Transactional
	public void notifyDonationApplied(Long memberId, Long postId) {
		create(Notification.donationApplied(memberId, postId));
	}

	@Transactional
	public void notifyBidPlaced(Long memberId, Long postId, Long bidPrice) {
		create(Notification.bidPlaced(memberId, postId, bidPrice));
	}

	@Transactional
	public void notifyBidOutbid(Long memberId, Long postId) {
		create(Notification.bidOutbid(memberId, postId));
	}

	@Transactional
	public void notifyBuyNowConfirmed(Long memberId, Long postId) {
		create(Notification.buyNowConfirmed(memberId, postId));
	}

	@Transactional
	public void notifyAuctionWon(Long memberId, Long postId) {
		create(Notification.auctionWon(memberId, postId));
	}

	@Transactional
	public void notifyPaymentCompleted(Long memberId, Long postId) {
		create(Notification.paymentCompleted(memberId, postId));
	}

	@Transactional
	public void notifySettlementCompleted(Long memberId, Long postId) {
		create(Notification.settlementCompleted(memberId, postId));
	}

	@Transactional
	public void notifyTradeCanceled(Long memberId, Long postId) {
		create(Notification.tradeCanceled(memberId, postId));
	}

	@Transactional
	public void notifyThanksMessageReceived(Long memberId, Long tradeId, String preview) {
		create(Notification.thanksMessageReceived(memberId, tradeId, preview));
	}

	@Transactional
	public void notifyChatNewMessage(Long memberId, Long chatRoomId, String preview) {
		create(Notification.chatNewMessage(memberId, chatRoomId, preview));
	}

	@Transactional
	public void notifyReportProcessed(Long memberId, Long reportId, boolean accepted) {
		create(Notification.reportProcessed(memberId, reportId, accepted));
	}

	private void create(Notification notification) {
		if (notification.getCreatedAt() == null) {
			notification.setCreatedAt(LocalDateTime.now());
		}
		notificationMapper.insert(notification);
		NotificationResponse response = NotificationResponse.from(notification);
		messagingTemplate.convertAndSendToUser(
			String.valueOf(notification.getMemberId()),
			"/queue/notifications",
			response
		);
		messagingTemplate.convertAndSend(
			"/topic/members/" + notification.getMemberId() + "/notifications",
			response
		);
	}

	@Transactional
	public void notifyAuctionExtended(Long memberId, Long postId, LocalDateTime newEndAt) {
		create(Notification.auctionExtended(memberId, postId, newEndAt));
	}
}
