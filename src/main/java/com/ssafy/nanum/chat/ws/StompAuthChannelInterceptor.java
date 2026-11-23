package com.ssafy.nanum.chat.ws;

import com.ssafy.nanum.chat.service.ChatRoomService;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import java.security.Principal;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

	private static final String BEARER_PREFIX = "Bearer ";
	private static final String SESSION_MEMBER_ID = "memberId";

	private final JwtProvider jwtProvider;
	private final ChatRoomService chatRoomService;

	public StompAuthChannelInterceptor(JwtProvider jwtProvider, ChatRoomService chatRoomService) {
		this.jwtProvider = jwtProvider;
		this.chatRoomService = chatRoomService;
	}

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
		StompCommand command = accessor.getCommand();
		if (command == StompCommand.CONNECT) {
			authenticate(accessor);
			return message;
		}
		if (command == StompCommand.SEND || command == StompCommand.SUBSCRIBE) {
			validateRoomAccess(accessor);
		}
		return message;
	}

	private void authenticate(StompHeaderAccessor accessor) {
		String token = resolveToken(accessor.getFirstNativeHeader("Authorization"));
		if (token == null || !jwtProvider.isAccessToken(token)) {
			throw new AccessDeniedException("인증이 필요합니다.");
		}
		UserPrincipal userPrincipal = jwtProvider.parse(token);
		if (!userPrincipal.isEnabled()) {
			throw new AccessDeniedException("활성 상태가 아닌 회원입니다.");
		}
		Long memberId = userPrincipal.memberId();
		accessor.setUser(new ChatPrincipal(memberId));
		if (accessor.getSessionAttributes() != null) {
			accessor.getSessionAttributes().put(SESSION_MEMBER_ID, memberId);
		}
	}

	private void validateRoomAccess(SimpMessageHeaderAccessor accessor) {
		String destination = accessor.getDestination();
		Long memberId = resolveMemberId(accessor);
		if (memberId == null || !StringUtils.hasText(destination)) {
			throw new AccessDeniedException("인증이 필요합니다.");
		}
		validateMemberTopicAccess(destination, memberId);
		Long chatRoomId = extractChatRoomId(destination);
		if (chatRoomId == null) {
			return;
		}
		chatRoomService.getParticipantRoom(chatRoomId, memberId);
	}

	private void validateMemberTopicAccess(String destination, Long memberId) {
		String prefix = "/topic/members/";
		String suffix = memberTopicSuffix(destination);
		if (!destination.startsWith(prefix)) {
			return;
		}
		if (suffix == null || !destination.endsWith(suffix)) {
			throw new AccessDeniedException("채팅 목록 구독 경로가 올바르지 않습니다.");
		}
		String pathMemberId = destination.substring(prefix.length(), destination.length() - suffix.length());
		try {
			if (!memberId.equals(Long.valueOf(pathMemberId))) {
				throw new AccessDeniedException("본인의 채팅 목록만 구독할 수 있습니다.");
			}
		} catch (NumberFormatException exception) {
			throw new AccessDeniedException("채팅 목록 구독 경로가 올바르지 않습니다.");
		}
	}

	private String memberTopicSuffix(String destination) {
		if (destination.endsWith("/chat-rooms")) {
			return "/chat-rooms";
		}
		if (destination.endsWith("/notifications")) {
			return "/notifications";
		}
		return null;
	}

	private Long resolveMemberId(SimpMessageHeaderAccessor accessor) {
		Principal principal = accessor.getUser();
		if (principal != null) {
			return Long.valueOf(principal.getName());
		}
		if (accessor.getSessionAttributes() == null) {
			return null;
		}
		Object memberId = accessor.getSessionAttributes().get(SESSION_MEMBER_ID);
		if (memberId instanceof Long value) {
			return value;
		}
		if (memberId instanceof String value) {
			return Long.valueOf(value);
		}
		return null;
	}

	private Long extractChatRoomId(String destination) {
		String prefix = null;
		if (destination.startsWith("/app/chat/")) {
			prefix = "/app/chat/";
		}
		if (destination.startsWith("/topic/chat/")) {
			prefix = "/topic/chat/";
		}
		if (prefix == null) {
			return null;
		}
		try {
			return Long.valueOf(destination.substring(prefix.length()));
		} catch (NumberFormatException exception) {
			throw new AccessDeniedException("채팅방 경로가 올바르지 않습니다.");
		}
	}

	private String resolveToken(String authorization) {
		if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
			return null;
		}
		return authorization.substring(BEARER_PREFIX.length());
	}
}
