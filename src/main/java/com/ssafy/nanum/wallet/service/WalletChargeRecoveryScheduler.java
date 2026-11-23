package com.ssafy.nanum.wallet.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WalletChargeRecoveryScheduler {

	private static final Logger log = LoggerFactory.getLogger(WalletChargeRecoveryScheduler.class);

	private final WalletChargeService walletChargeService;

	public WalletChargeRecoveryScheduler(WalletChargeService walletChargeService) {
		this.walletChargeService = walletChargeService;
	}

	@Scheduled(fixedDelayString = "PT2M")
	@SchedulerLock(name = "walletChargeRecoveryScheduler.reconcileRecoverableCharges", lockAtMostFor = "PT90S", lockAtLeastFor = "PT5S")
	public void reconcileRecoverableCharges() {
		int recovered = walletChargeService.reconcileRecoverableCharges();
		if (recovered > 0) {
			log.info("Wallet charge reconciliation completed. recovered={}", recovered);
		}
	}
}
