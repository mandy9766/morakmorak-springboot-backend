package com.ssafy.nanum.notification.repository;

import com.ssafy.nanum.notification.domain.Notification;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface NotificationMapper {

	void insert(Notification notification);

	Optional<Notification> findById(
		@Param("notificationId") Long notificationId,
		@Param("memberId") Long memberId
	);

	List<Notification> listByMember(
		@Param("memberId") Long memberId,
		@Param("cursor") Long cursor,
		@Param("size") int size
	);

	long unreadCount(@Param("memberId") Long memberId);

	int markRead(
		@Param("notificationId") Long notificationId,
		@Param("memberId") Long memberId
	);

	int markAllRead(@Param("memberId") Long memberId);
}
