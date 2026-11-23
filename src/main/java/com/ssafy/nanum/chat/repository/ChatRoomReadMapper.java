package com.ssafy.nanum.chat.repository;

import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface ChatRoomReadMapper {

	Optional<Long> findLastReadMessageId(
		@Param("chatRoomId") Long chatRoomId,
		@Param("memberId") Long memberId
	);

	void upsert(
		@Param("chatRoomId") Long chatRoomId,
		@Param("memberId") Long memberId,
		@Param("lastReadMessageId") Long lastReadMessageId
	);
}
