package com.ssafy.nanum.chat.repository;

import com.ssafy.nanum.chat.domain.ChatRoom;
import com.ssafy.nanum.chat.dto.ChatRoomDetailResponse;
import com.ssafy.nanum.chat.dto.ChatRoomSummary;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface ChatRoomMapper {

	void insert(ChatRoom chatRoom);

	Optional<ChatRoom> findByTradeId(@Param("tradeId") Long tradeId);

	Optional<ChatRoom> findByPostId(@Param("postId") Long postId);

	Optional<ChatRoom> findById(@Param("chatRoomId") Long chatRoomId);

	Optional<ChatRoomDetailResponse> findDetailById(
		@Param("chatRoomId") Long chatRoomId,
		@Param("memberId") Long memberId
	);

	List<ChatRoomSummary> listByMember(@Param("memberId") Long memberId);

	Optional<ChatRoomSummary> findSummaryById(
		@Param("chatRoomId") Long chatRoomId,
		@Param("memberId") Long memberId
	);

	long countUnread(
		@Param("chatRoomId") Long chatRoomId,
		@Param("memberId") Long memberId
	);

	void updateStatus(
		@Param("chatRoomId") Long chatRoomId,
		@Param("status") ChatRoom.Status status
	);

	void updateLastMessageIfNewer(
		@Param("chatRoomId") Long chatRoomId,
		@Param("lastMessageId") Long lastMessageId,
		@Param("lastMessageContent") String lastMessageContent,
		@Param("lastMessageAt") LocalDateTime lastMessageAt
	);
}
