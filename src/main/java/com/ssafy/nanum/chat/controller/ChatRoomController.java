package com.ssafy.nanum.chat.controller;

import com.ssafy.nanum.chat.dto.ChatMessageResponse;
import com.ssafy.nanum.chat.dto.ChatReadRequest;
import com.ssafy.nanum.chat.dto.ChatRoomResponse;
import com.ssafy.nanum.chat.service.ChatRoomService;
import com.ssafy.nanum.chat.service.MessageService;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat-rooms")
public class ChatRoomController {

	private final ChatRoomService chatRoomService;
	private final MessageService messageService;

	public ChatRoomController(ChatRoomService chatRoomService, MessageService messageService) {
		this.chatRoomService = chatRoomService;
		this.messageService = messageService;
	}

	@GetMapping
	public ResponseEntity<List<ChatRoomResponse>> list(@AuthMember Long memberId) {
		return ResponseEntity.ok(chatRoomService.listByMember(memberId));
	}

	@GetMapping("/{chatRoomId}")
	public ResponseEntity<ChatRoomResponse> getDetail(
		@AuthMember Long memberId,
		@PathVariable Long chatRoomId
	) {
		return ResponseEntity.ok(chatRoomService.getDetail(chatRoomId, memberId));
	}

	@GetMapping("/{chatRoomId}/messages")
		public ResponseEntity<List<ChatMessageResponse>> listMessages(
			@AuthMember Long memberId,
			@PathVariable Long chatRoomId,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "30") int size,
			@RequestParam(defaultValue = "false") boolean fromLastRead
		) {
			return ResponseEntity.ok(messageService.listMessages(chatRoomId, memberId, cursor, size, fromLastRead));
		}

	@PatchMapping("/{chatRoomId}/read")
	public ResponseEntity<Void> markRead(
		@AuthMember Long memberId,
		@PathVariable Long chatRoomId,
		@RequestBody(required = false) ChatReadRequest request
	) {
		Long lastReadMessageId = request == null ? null : request.lastReadMessageId();
		messageService.markRead(chatRoomId, memberId, lastReadMessageId);
		return ResponseEntity.noContent().build();
	}
}
