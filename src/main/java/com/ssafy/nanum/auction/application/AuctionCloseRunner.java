package com.ssafy.nanum.auction.application;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

@Component
public class AuctionCloseRunner {

	private static final Logger log = LoggerFactory.getLogger(AuctionCloseRunner.class);

	private final AuctionService auctionService;
	private final AuctionCloseProperties properties;

	public AuctionCloseRunner(AuctionService auctionService, AuctionCloseProperties properties) {
		this.auctionService = auctionService;
		this.properties = properties;
	}

	public AuctionCloseResult closeEndedAuctions() {
		List<Long> auctionIds = auctionService.findOpenEndedBefore(LocalDateTime.now());
		return drain(auctionIds, properties.getThreads());
	}

	public AuctionCloseResult drain(List<Long> auctionIds, int threads) {
		if (auctionIds == null || auctionIds.isEmpty()) {
			return new AuctionCloseResult(0, 0, 0);
		}

		int workerCount = Math.max(1, threads);
		if (workerCount == 1) {
			return drainSequentially(auctionIds);
		}
		return drainInParallel(auctionIds, workerCount);
	}

	private AuctionCloseResult drainSequentially(List<Long> auctionIds) {
		int successCount = 0;
		int failCount = 0;
		for (Long auctionId : auctionIds) {
			if (closeOne(auctionId)) {
				successCount++;
			} else {
				failCount++;
			}
		}
		return new AuctionCloseResult(auctionIds.size(), successCount, failCount);
	}

	private AuctionCloseResult drainInParallel(List<Long> auctionIds, int threads) {
		ThreadPoolTaskExecutor executor = newExecutor(threads, auctionIds.size());
		AtomicInteger successCount = new AtomicInteger();
		AtomicInteger failCount = new AtomicInteger();
		try {
			List<Future<?>> futures = new ArrayList<>(auctionIds.size());
			for (Long auctionId : auctionIds) {
				futures.add(executor.submit(() -> {
					if (closeOne(auctionId)) {
						successCount.incrementAndGet();
					} else {
						failCount.incrementAndGet();
					}
				}));
			}
			waitForAll(futures);
		} finally {
			executor.shutdown();
		}
		return new AuctionCloseResult(auctionIds.size(), successCount.get(), failCount.get());
	}

	private ThreadPoolTaskExecutor newExecutor(int threads, int taskCount) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(threads);
		executor.setMaxPoolSize(threads);
		executor.setQueueCapacity(Math.max(threads, taskCount));
		executor.setThreadNamePrefix("auction-close-");
		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.initialize();
		return executor;
	}

	private void waitForAll(List<Future<?>> futures) {
		for (Future<?> future : futures) {
			try {
				future.get();
			} catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("Interrupted while waiting for auction close workers", exception);
			} catch (ExecutionException exception) {
				log.warn("Unexpected auction close worker failure", exception);
			}
		}
	}

	private boolean closeOne(Long auctionId) {
		try {
			auctionService.closeEndedAuction(auctionId);
			return true;
		} catch (RuntimeException exception) {
			log.warn("Failed to close ended auction. auctionId={}", auctionId, exception);
			return false;
		}
	}

	public record AuctionCloseResult(int scanned, int success, int failed) {
	}
}
