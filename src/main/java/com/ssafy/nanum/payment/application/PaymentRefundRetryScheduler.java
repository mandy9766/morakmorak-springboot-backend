package com.ssafy.nanum.payment.application;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** AFTER_COMMIT 환불이 실패·유실돼 HELD 로 남은 결제를 주기적으로 보정 환불한다. */
@Component
public class PaymentRefundRetryScheduler {

	private static final Logger log = LoggerFactory.getLogger(PaymentRefundRetryScheduler.class);

	private final PaymentService paymentService;

	public PaymentRefundRetryScheduler(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@Scheduled(fixedDelayString = "PT5M")
	@SchedulerLock(name = "paymentRefundRetryScheduler.retryPendingRefunds", lockAtMostFor = "PT4M", lockAtLeastFor = "PT10S")
	public void retryPendingRefunds() {
		int refunded = paymentService.retryPendingRefunds();
		if (refunded > 0) {
			log.info("Pending refunds recovered. count={}", refunded);
		}
	}
}
