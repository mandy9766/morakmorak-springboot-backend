package com.ssafy.nanum.chat.ws;

import com.ssafy.nanum.chat.dto.ChatMessageRequest;
import com.ssafy.nanum.chat.dto.ChatMessageResponse;
import com.ssafy.nanum.chat.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

@Controller
@Validated
public class ChatStompController {

	private static final String SESSION_MEMBER_ID = "memberId";

	private final MessageService messageService;
	private final SimpMessagingTemplate messagingTemplate;

	public ChatStompController(
		MessageService messageService,
		SimpMessagingTemplate messagingTemplate
	) {
		this.messageService = messageService;
		this.messagingTemplate = messagingTemplate;
	}

	@MessageMapping("/chat/{chatRoomId}")
	public void send(
		@DestinationVariable Long chatRoomId,
		@Valid @Payload ChatMessageRequest request,
		SimpMessageHeaderAccessor accessor
	) {
		Long memberId = resolveMemberId(accessor);
		ChatMessageResponse message = messageService.send(chatRoomId, memberId, request);
		messagingTemplate.convertAndSend("/topic/chat/" + chatRoomId, message);
	}

	private Long resolveMemberId(SimpMessageHeaderAccessor accessor) {
		if (accessor.getUser() != null) {
			return Long.valueOf(accessor.getUser().getName());
		}
		Object memberId = accessor.getSessionAttributes() == null
			? null
			: accessor.getSessionAttributes().get(SESSION_MEMBER_ID);
		if (memberId instanceof Long value) {
			return value;
		}
		if (memberId instanceof String value) {
			return Long.valueOf(value);
		}
		throw new IllegalStateException("인증된 채팅 사용자 정보를 찾을 수 없습니다.");
	}
}
