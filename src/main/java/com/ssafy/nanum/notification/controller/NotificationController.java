package com.ssafy.nanum.notification.controller;

import com.ssafy.nanum.global.security.annotation.AuthMember;
import com.ssafy.nanum.notification.dto.NotificationResponse;
import com.ssafy.nanum.notification.service.NotificationService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

	private final NotificationService notificationService;

	public NotificationController(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@GetMapping
	public ResponseEntity<List<NotificationResponse>> list(
		@AuthMember Long memberId,
		@RequestParam(required = false) Long cursor,
		@RequestParam(defaultValue = "20") int size
	) {
		return ResponseEntity.ok(notificationService.list(memberId, cursor, size));
	}

	@GetMapping("/unread-count")
	public ResponseEntity<Long> unreadCount(@AuthMember Long memberId) {
		return ResponseEntity.ok(notificationService.unreadCount(memberId));
	}

	@PatchMapping("/{notificationId}/read")
	public ResponseEntity<Void> markRead(
		@AuthMember Long memberId,
		@PathVariable Long notificationId
	) {
		notificationService.markRead(memberId, notificationId);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/read-all")
	public ResponseEntity<Void> markAllRead(@AuthMember Long memberId) {
		notificationService.markAllRead(memberId);
		return ResponseEntity.noContent().build();
	}
}
