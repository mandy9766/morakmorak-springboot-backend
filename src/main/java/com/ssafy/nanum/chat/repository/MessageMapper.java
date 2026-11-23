package com.ssafy.nanum.chat.repository;

import com.ssafy.nanum.chat.domain.Message;
import com.ssafy.nanum.chat.domain.MessageLocation;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface MessageMapper {

	void insert(Message message);

	void insertLocation(MessageLocation location);

	Optional<Message> findById(@Param("messageId") Long messageId);

	Optional<Long> findLatestMessageId(@Param("chatRoomId") Long chatRoomId);

	List<Message> listByRoom(
		@Param("chatRoomId") Long chatRoomId,
		@Param("cursor") Long cursor,
		@Param("size") int size
	);

	List<Message> listByRoomAfter(
		@Param("chatRoomId") Long chatRoomId,
		@Param("afterMessageId") Long afterMessageId,
		@Param("size") int size
	);
}
