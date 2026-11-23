package com.ssafy.nanum.chat.ws;

import com.ssafy.nanum.chat.domain.ChatRoom;
import com.ssafy.nanum.chat.dto.ChatRoomResponse;
import com.ssafy.nanum.chat.repository.ChatRoomMapper;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class ChatRoomUpdatePublisher {

	private final ChatRoomMapper chatRoomMapper;
	private final SimpMessagingTemplate messagingTemplate;

	public ChatRoomUpdatePublisher(ChatRoomMapper chatRoomMapper, SimpMessagingTemplate messagingTemplate) {
		this.chatRoomMapper = chatRoomMapper;
		this.messagingTemplate = messagingTemplate;
	}

	public void publish(Long chatRoomId) {
		chatRoomMapper.findById(chatRoomId)
			.ifPresent(chatRoom -> {
				publishForMember(chatRoom, chatRoom.getSellerId());
				publishForMember(chatRoom, chatRoom.getBuyerId());
			});
	}

	private void publishForMember(ChatRoom chatRoom, Long memberId) {
		chatRoomMapper.findSummaryById(chatRoom.getChatRoomId(), memberId)
			.map(summary -> ChatRoomResponse.from(summary, memberId))
			.ifPresent(response -> messagingTemplate.convertAndSend(
				"/topic/members/" + memberId + "/chat-rooms",
				response
			));
	}
}
