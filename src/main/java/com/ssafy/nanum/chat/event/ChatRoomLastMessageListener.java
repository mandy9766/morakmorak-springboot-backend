package com.ssafy.nanum.chat.event;

import com.ssafy.nanum.chat.repository.ChatRoomMapper;
import com.ssafy.nanum.chat.ws.ChatRoomUpdatePublisher;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ChatRoomLastMessageListener {

	private static final int MAX_ATTEMPTS = 3;

	private final ChatRoomMapper chatRoomMapper;
	private final ChatRoomUpdatePublisher chatRoomUpdatePublisher;
	private final TransactionTemplate transactionTemplate;

	public ChatRoomLastMessageListener(
		ChatRoomMapper chatRoomMapper,
		ChatRoomUpdatePublisher chatRoomUpdatePublisher,
		TransactionTemplate transactionTemplate
	) {
		this.chatRoomMapper = chatRoomMapper;
		this.chatRoomUpdatePublisher = chatRoomUpdatePublisher;
		this.transactionTemplate = transactionTemplate;
	}

	@Async("chatEventExecutor")
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(ChatRoomLastMessageChanged event) {
		runWithRetry(() -> updateLastMessage(event));
		chatRoomUpdatePublisher.publish(event.chatRoomId());
	}

	private void updateLastMessage(ChatRoomLastMessageChanged event) {
		transactionTemplate.executeWithoutResult(status ->
			chatRoomMapper.updateLastMessageIfNewer(
				event.chatRoomId(),
				event.messageId(),
				event.content(),
				event.createdAt()
			)
		);
	}

	private void runWithRetry(Runnable action) {
		RuntimeException lastException = null;
		for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt += 1) {
			try {
				action.run();
				return;
			} catch (DeadlockLoserDataAccessException | CannotAcquireLockException exception) {
				lastException = exception;
				sleepBackoff(attempt);
			}
		}
		throw lastException;
	}

	private void sleepBackoff(int attempt) {
		try {
			Thread.sleep(25L * attempt * attempt);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while retrying chat last-message update.", exception);
		}
	}
}
