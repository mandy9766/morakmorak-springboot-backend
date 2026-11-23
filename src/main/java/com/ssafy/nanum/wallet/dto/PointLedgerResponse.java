package com.ssafy.nanum.wallet.dto;

import com.ssafy.nanum.wallet.domain.PointLedger;
import java.time.LocalDateTime;

public record PointLedgerResponse(
	Long ledgerId,
	String type,
	Long amount,
	Long signedAmount,
	String direction,
	String refType,
	Long refId,
	LocalDateTime createdAt
) {

	public static PointLedgerResponse from(PointLedger ledger) {
		return new PointLedgerResponse(
			ledger.getLedgerId(),
			ledger.getType().name(),
			ledger.getAmount(),
			ledger.getSignedAmount() == null ? ledger.getAmount() : ledger.getSignedAmount(),
			ledger.getDirection() == null ? PointLedger.Direction.IN.name() : ledger.getDirection().name(),
			ledger.getRefType(),
			ledger.getRefId(),
			ledger.getCreatedAt()
		);
	}
}
