package com.ssafy.nanum.chat.service;

import com.ssafy.nanum.chat.domain.ChatRoom;
import com.ssafy.nanum.chat.dto.ChatRoomResponse;
import com.ssafy.nanum.chat.repository.ChatRoomMapper;
import com.ssafy.nanum.chat.ws.ChatRoomUpdatePublisher;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChatRoomService {

	private static final String TRADE_STARTED_MESSAGE = "거래가 시작되었어요.";
	private static final String TRADE_COMPLETED_MESSAGE = "거래가 완료되었어요.";
	private static final String TRADE_CANCELED_MESSAGE = "거래가 취소되었어요.";

	private final ChatRoomMapper chatRoomMapper;
	private final MessageService messageService;
	private final ObjectProvider<ChatRoomUpdatePublisher> chatRoomUpdatePublisher;

	public ChatRoomService(
		ChatRoomMapper chatRoomMapper,
		MessageService messageService,
		ObjectProvider<ChatRoomUpdatePublisher> chatRoomUpdatePublisher
	) {
		this.chatRoomMapper = chatRoomMapper;
		this.messageService = messageService;
		this.chatRoomUpdatePublisher = chatRoomUpdatePublisher;
	}

	public List<ChatRoomResponse> listByMember(Long memberId) {
		return chatRoomMapper.listByMember(memberId).stream()
			.map(summary -> ChatRoomResponse.from(summary, memberId))
			.toList();
	}

	public ChatRoomResponse getDetail(Long chatRoomId, Long memberId) {
		ChatRoom chatRoom = getParticipantRoom(chatRoomId, memberId);
		return chatRoomMapper.findDetailById(chatRoomId, memberId)
			.map(detail -> ChatRoomResponse.from(detail, memberId, chatRoomMapper.countUnread(chatRoomId, memberId)))
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
	}

	public ChatRoom getParticipantRoom(Long chatRoomId, Long memberId) {
		ChatRoom chatRoom = chatRoomMapper.findById(chatRoomId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		if (!chatRoom.isParticipant(memberId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return chatRoom;
	}

	public Long findChatRoomIdByTradeId(Long tradeId) {
		return chatRoomMapper.findByTradeId(tradeId)
			.map(ChatRoom::getChatRoomId)
			.orElse(null);
	}

	@Transactional
	public Long createForTrade(Long tradeId, Long sellerId, Long buyerId) {
		ChatRoom chatRoom = ChatRoom.create(tradeId, sellerId, buyerId);
		chatRoomMapper.insert(chatRoom);
		return chatRoom.getChatRoomId();
	}

	@Transactional
	public void addTradeStartedSystemMessage(Long chatRoomId) {
		addSystemMessage(chatRoomId, TRADE_STARTED_MESSAGE);
		publishRoomUpdate(chatRoomId);
	}

	@Transactional
	public void addDonationSelectedSystemMessage(Long postId) {
		chatRoomMapper.findByPostId(postId)
			.ifPresent(chatRoom -> {
				addSystemMessage(chatRoom.getChatRoomId(), TRADE_STARTED_MESSAGE);
				publishRoomUpdate(chatRoom.getChatRoomId());
			});
	}

	@Transactional
	public void completeForTrade(Long tradeId) {
		chatRoomMapper.findByTradeId(tradeId)
			.ifPresent(chatRoom -> {
				addSystemMessage(chatRoom.getChatRoomId(), TRADE_COMPLETED_MESSAGE);
				chatRoomMapper.updateStatus(
					chatRoom.getChatRoomId(),
					ChatRoom.Status.COMPLETED
				);
				publishRoomUpdate(chatRoom.getChatRoomId());
			});
	}

	@Transactional
	public void cancelForTrade(Long tradeId) {
		chatRoomMapper.findByTradeId(tradeId)
			.ifPresent(chatRoom -> {
				addSystemMessage(chatRoom.getChatRoomId(), TRADE_CANCELED_MESSAGE);
				chatRoomMapper.updateStatus(
					chatRoom.getChatRoomId(),
					ChatRoom.Status.CANCELED
				);
				publishRoomUpdate(chatRoom.getChatRoomId());
			});
	}

	private void addSystemMessage(Long chatRoomId, String content) {
		messageService.sendSystem(chatRoomId, content);
	}

	private void publishRoomUpdate(Long chatRoomId) {
		ChatRoomUpdatePublisher publisher = chatRoomUpdatePublisher.getIfAvailable();
		if (publisher != null) {
			publisher.publish(chatRoomId);
		}
	}
}
