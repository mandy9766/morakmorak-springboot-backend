package com.ssafy.nanum.auction.application;

import com.ssafy.nanum.auction.application.AuctionCloseRunner.AuctionCloseResult;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuctionCloseScheduler {

	private static final Logger log = LoggerFactory.getLogger(AuctionCloseScheduler.class);

	private final AuctionCloseRunner auctionCloseRunner;

	public AuctionCloseScheduler(AuctionCloseRunner auctionCloseRunner) {
		this.auctionCloseRunner = auctionCloseRunner;
	}

	@Scheduled(fixedDelayString = "PT1M")
	@SchedulerLock(name = "auctionCloseScheduler.closeEndedAuctions", lockAtMostFor = "PT55S", lockAtLeastFor = "PT5S")
	public void closeEndedAuctions() {
		AuctionCloseResult result = auctionCloseRunner.closeEndedAuctions();
		if (result.scanned() > 0) {
			log.info(
				"Auction close scheduler finished. scanned={}, success={}, failed={}",
				result.scanned(),
				result.success(),
				result.failed()
			);
		}
	}
}
