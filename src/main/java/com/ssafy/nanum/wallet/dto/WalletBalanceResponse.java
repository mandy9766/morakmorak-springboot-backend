package com.ssafy.nanum.wallet.dto;

import com.ssafy.nanum.wallet.domain.Wallet;

public record WalletBalanceResponse(
	Long available,
	Long held,
	Long total
) {

	public static WalletBalanceResponse from(Wallet wallet) {
		return new WalletBalanceResponse(wallet.getAvailable(), wallet.getHeld(), wallet.total());
	}
}
