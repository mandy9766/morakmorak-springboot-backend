package com.ssafy.nanum.chat.service;

import com.ssafy.nanum.chat.domain.ChatRoom;
import com.ssafy.nanum.chat.domain.Message;
import com.ssafy.nanum.chat.domain.MessageLocation;
import com.ssafy.nanum.chat.dto.ChatLocationRequest;
import com.ssafy.nanum.chat.dto.ChatMessageRequest;
import com.ssafy.nanum.chat.event.ChatRoomLastMessageChanged;
import com.ssafy.nanum.chat.dto.ChatMessageResponse;
import com.ssafy.nanum.chat.event.ChatMessageSent;
import com.ssafy.nanum.chat.repository.ChatRoomMapper;
import com.ssafy.nanum.chat.repository.ChatRoomReadMapper;
import com.ssafy.nanum.chat.repository.MessageMapper;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class MessageService {

	private static final int LAST_MESSAGE_MAX_LENGTH = 500;
	private static final String LOCATION_LAST_MESSAGE = "장소를 공유했어요";
	private static final BigDecimal MIN_LATITUDE = BigDecimal.valueOf(-90);
	private static final BigDecimal MAX_LATITUDE = BigDecimal.valueOf(90);
	private static final BigDecimal MIN_LONGITUDE = BigDecimal.valueOf(-180);
	private static final BigDecimal MAX_LONGITUDE = BigDecimal.valueOf(180);

	private final ChatRoomMapper chatRoomMapper;
	private final MessageMapper messageMapper;
	private final ChatRoomReadMapper chatRoomReadMapper;
	private final ApplicationEventPublisher eventPublisher;

	public MessageService(
		ChatRoomMapper chatRoomMapper,
		MessageMapper messageMapper,
		ChatRoomReadMapper chatRoomReadMapper,
		ApplicationEventPublisher eventPublisher
	) {
		this.chatRoomMapper = chatRoomMapper;
		this.messageMapper = messageMapper;
		this.chatRoomReadMapper = chatRoomReadMapper;
		this.eventPublisher = eventPublisher;
	}

	public List<ChatMessageResponse> listMessages(Long chatRoomId, Long memberId, Long cursor, int size, boolean fromLastRead) {
		validateParticipant(chatRoomId, memberId);
		int boundedSize = Math.max(1, Math.min(size, 50));
		List<Message> messages = listMessageWindow(chatRoomId, memberId, cursor, boundedSize, fromLastRead);
		return messages.stream()
			.sorted(Comparator.comparing(Message::getMessageId))
			.map(message -> ChatMessageResponse.from(message, memberId))
			.toList();
	}

	private List<Message> listMessageWindow(
		Long chatRoomId,
		Long memberId,
		Long cursor,
		int size,
		boolean fromLastRead
	) {
		if (cursor != null || !fromLastRead) {
			return messageMapper.listByRoom(chatRoomId, cursor, size);
		}
		Long lastReadMessageId = chatRoomReadMapper.findLastReadMessageId(chatRoomId, memberId).orElse(null);
		if (lastReadMessageId == null) {
			return messageMapper.listByRoom(chatRoomId, null, size);
		}
		List<Message> unreadWindow = messageMapper.listByRoomAfter(chatRoomId, lastReadMessageId, size);
		return unreadWindow.isEmpty()
			? messageMapper.listByRoom(chatRoomId, null, size)
			: unreadWindow;
	}

	@Transactional
	public ChatMessageResponse send(Long chatRoomId, Long senderId, ChatMessageRequest request) {
		if (request == null) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "메시지를 입력해 주세요.", "content");
		}
		Message.MessageType messageType = parseMessageType(request.messageType());
		if (messageType == Message.MessageType.LOCATION) {
			return sendLocation(chatRoomId, senderId, request.content(), request.location());
		}
		if (messageType == Message.MessageType.TEXT) {
			return sendText(chatRoomId, senderId, request.content());
		}
		throw new BusinessException(ErrorCode.VALIDATION_FAILED, "지원하지 않는 메시지 형식입니다.", "messageType");
	}

	@Transactional
	public ChatMessageResponse sendText(Long chatRoomId, Long senderId, String content) {
		ChatRoom chatRoom = validateParticipant(chatRoomId, senderId);
		if (chatRoom.isClosed()) {
			throw new BusinessException(ErrorCode.CHAT_ROOM_CLOSED);
		}
		String normalized = normalizeContent(content);
		Message message = Message.text(chatRoomId, senderId, normalized);
		messageMapper.insert(message);
		message = messageMapper.findById(message.getMessageId()).orElse(message);
		markRead(chatRoomId, senderId, message.getMessageId());
		eventPublisher.publishEvent(new ChatRoomLastMessageChanged(
			chatRoomId,
			message.getMessageId(),
			truncateLastMessage(normalized),
			message.getCreatedAt()
		));
		Long receiverId = chatRoom.counterpartId(senderId);
		if (receiverId != null) {
			eventPublisher.publishEvent(new ChatMessageSent(
				chatRoomId,
				senderId,
				receiverId,
				message.getMessageId(),
				truncatePreview(normalized)
			));
		}
		return ChatMessageResponse.from(message, senderId);
	}

	private ChatMessageResponse sendLocation(
		Long chatRoomId,
		Long senderId,
		String content,
		ChatLocationRequest locationRequest
	) {
		ChatRoom chatRoom = validateParticipant(chatRoomId, senderId);
		if (chatRoom.isClosed()) {
			throw new BusinessException(ErrorCode.CHAT_ROOM_CLOSED);
		}
		MessageLocation location = normalizeLocation(content, locationRequest);
		String normalizedContent = normalizeContent(location.getName());
		Message message = Message.location(chatRoomId, senderId, normalizedContent, location);
		messageMapper.insert(message);
		location.setMessageId(message.getMessageId());
		messageMapper.insertLocation(location);
		message = messageMapper.findById(message.getMessageId()).orElse(message);
		markRead(chatRoomId, senderId, message.getMessageId());
		eventPublisher.publishEvent(new ChatRoomLastMessageChanged(
			chatRoomId,
			message.getMessageId(),
			LOCATION_LAST_MESSAGE,
			message.getCreatedAt()
		));
		Long receiverId = chatRoom.counterpartId(senderId);
		if (receiverId != null) {
			eventPublisher.publishEvent(new ChatMessageSent(
				chatRoomId,
				senderId,
				receiverId,
				message.getMessageId(),
				LOCATION_LAST_MESSAGE
			));
		}
		return ChatMessageResponse.from(message, senderId);
	}

	@Transactional
	public ChatMessageResponse sendSystem(Long chatRoomId, String content) {
		Message message = Message.system(chatRoomId, content);
		messageMapper.insert(message);
		message = messageMapper.findById(message.getMessageId()).orElse(message);
		chatRoomMapper.updateLastMessageIfNewer(
			chatRoomId,
			message.getMessageId(),
			truncateLastMessage(content),
			message.getCreatedAt()
		);
		return ChatMessageResponse.from(message, null);
	}

	@Transactional
	public void markRead(Long chatRoomId, Long memberId, Long lastReadMessageId) {
		validateParticipant(chatRoomId, memberId);
		Long readMessageId = lastReadMessageId;
		if (readMessageId == null) {
			readMessageId = messageMapper.findLatestMessageId(chatRoomId).orElse(null);
		} else {
			validateMessageInRoom(chatRoomId, readMessageId);
		}
		if (readMessageId == null) {
			return;
		}
		chatRoomReadMapper.upsert(chatRoomId, memberId, readMessageId);
	}

	private void validateMessageInRoom(Long chatRoomId, Long messageId) {
		Message message = messageMapper.findById(messageId)
			.orElseThrow(() -> new BusinessException(
				ErrorCode.VALIDATION_FAILED,
				"읽음 처리할 메시지를 찾을 수 없습니다.",
				"lastReadMessageId"
			));
		if (!chatRoomId.equals(message.getChatRoomId()) || message.getDeletedAt() != null) {
			throw new BusinessException(
				ErrorCode.VALIDATION_FAILED,
				"읽음 처리할 메시지가 채팅방에 속하지 않습니다.",
				"lastReadMessageId"
			);
		}
	}

	private ChatRoom validateParticipant(Long chatRoomId, Long memberId) {
		ChatRoom chatRoom = chatRoomMapper.findById(chatRoomId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
		if (!chatRoom.isParticipant(memberId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return chatRoom;
	}

	private String normalizeContent(String content) {
		if (content == null || content.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "메시지를 입력해 주세요.", "content");
		}
		String normalized = content.trim();
		if (normalized.length() > 1000) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "메시지는 1000자 이하로 입력해 주세요.", "content");
		}
		return normalized;
	}

	private Message.MessageType parseMessageType(String value) {
		if (value == null || value.isBlank()) {
			return Message.MessageType.TEXT;
		}
		try {
			return Message.MessageType.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException exception) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "지원하지 않는 메시지 형식입니다.", "messageType");
		}
	}

	private MessageLocation normalizeLocation(String content, ChatLocationRequest request) {
		if (request == null) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "장소 정보를 입력해 주세요.", "location");
		}
		String name = normalizeLocationText(
			request.name() == null || request.name().isBlank() ? content : request.name(),
			"location.name",
			100,
			true
		);
		String address = normalizeLocationText(request.address(), "location.address", 255, false);
		String provider = normalizeLocationText(request.provider(), "location.provider", 20, false);
		String placeId = normalizeLocationText(request.placeId(), "location.placeId", 100, false);
		validateCoordinate(request.latitude(), MIN_LATITUDE, MAX_LATITUDE, "location.latitude");
		validateCoordinate(request.longitude(), MIN_LONGITUDE, MAX_LONGITUDE, "location.longitude");
		return new MessageLocation(
			name,
			address,
			request.latitude(),
			request.longitude(),
			provider,
			placeId
		);
	}

	private String normalizeLocationText(String value, String field, int maxLength, boolean required) {
		if (value == null || value.isBlank()) {
			if (required) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED, "장소 이름을 입력해 주세요.", field);
			}
			return null;
		}
		String normalized = value.trim();
		if (normalized.length() > maxLength) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "장소 정보가 너무 깁니다.", field);
		}
		return normalized;
	}

	private void validateCoordinate(BigDecimal value, BigDecimal min, BigDecimal max, String field) {
		if (value == null || value.compareTo(min) < 0 || value.compareTo(max) > 0) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "좌표 값이 올바르지 않습니다.", field);
		}
	}

	private String truncateLastMessage(String content) {
		if (content == null || content.length() <= LAST_MESSAGE_MAX_LENGTH) {
			return content;
		}
		return content.substring(0, LAST_MESSAGE_MAX_LENGTH);
	}

	private String truncatePreview(String content) {
		if (content == null || content.length() <= 100) {
			return content;
		}
		return content.substring(0, 100);
	}
}
