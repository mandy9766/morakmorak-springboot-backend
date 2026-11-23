package com.ssafy.nanum.wallet.service;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.wallet.domain.PointLedger;
import com.ssafy.nanum.wallet.domain.Wallet;
import com.ssafy.nanum.wallet.dto.PointLedgerResponse;
import com.ssafy.nanum.wallet.dto.WalletBalanceResponse;
import com.ssafy.nanum.wallet.repository.PointLedgerMapper;
import com.ssafy.nanum.wallet.repository.WalletMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class WalletService {

	private final WalletMapper walletMapper;
	private final PointLedgerMapper pointLedgerMapper;

	public WalletService(WalletMapper walletMapper, PointLedgerMapper pointLedgerMapper) {
		this.walletMapper = walletMapper;
		this.pointLedgerMapper = pointLedgerMapper;
	}

	@Transactional
	public void createWallet(Long memberId) {
		walletMapper.insertWallet(memberId);
	}

	@Transactional
	public WalletBalanceResponse deposit(Long memberId, Long amount, String refType, Long refId) {
		validateAmount(amount);
		ensureUpdated(walletMapper.deposit(memberId, amount));
		insertLedger(memberId, PointLedger.Type.DEPOSIT, amount, refType, refId);
		return WalletBalanceResponse.from(getWallet(memberId));
	}

	@Transactional
	public void hold(Long memberId, Long amount, String refType, Long refId) {
		hold(memberId, amount, refType, refId, PointLedger.Type.HOLD);
	}

	@Transactional
	public void holdBuyNow(Long memberId, Long amount, String refType, Long refId) {
		hold(memberId, amount, refType, refId, PointLedger.Type.BUYNOW);
	}

	private void hold(Long memberId, Long amount, String refType, Long refId, PointLedger.Type ledgerType) {
		validateAmount(amount);
		Wallet wallet = walletMapper.findByMemberIdForUpdate(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
		if (wallet.getAvailable() < amount) {
			throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE);
		}
		ensureUpdated(walletMapper.deduct(memberId, amount));
		insertLedger(memberId, ledgerType, amount, refType, refId);
	}

	@Transactional
	public void release(Long memberId, Long amount, String refType, Long refId) {
		validateAmount(amount);
		walletMapper.findByMemberIdForUpdate(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
		ensureUpdated(walletMapper.restore(memberId, amount));
		insertLedger(memberId, PointLedger.Type.RELEASE, amount, refType, refId);
	}

	@Transactional
	public void settleTrade(Long buyerId, Long sellerId, Long amount, Long tradeId) {
		validateAmount(amount);
		// 데드락 방지: 다중 지갑 X락은 member_id 오름차순으로 순서 고정
		lockWalletsInOrder(buyerId, sellerId);
		ensureUpdated(walletMapper.settleToSeller(buyerId, sellerId, amount));
		insertLedger(buyerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
		insertLedger(sellerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
	}

	@Transactional
	public WalletBalanceResponse getBalance(Long memberId) {
		return WalletBalanceResponse.from(getWallet(memberId));
	}

	@Transactional(readOnly = true)
	public PageResponse<PointLedgerResponse> listLedger(Long memberId, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		long totalElements = pointLedgerMapper.countByMember(memberId);
		return PageResponse.of(
			pointLedgerMapper.listByMember(memberId, safeSize, offset).stream()
				.map(PointLedgerResponse::from)
				.toList(),
			safePage,
			safeSize,
			totalElements
		);
	}

	private Wallet getWallet(Long memberId) {
		return walletMapper.findByMemberId(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
	}

	private void lockWalletsInOrder(Long memberIdA, Long memberIdB) {
		long first = Math.min(memberIdA, memberIdB);
		long second = Math.max(memberIdA, memberIdB);
		lockWallet(first);
		lockWallet(second);
	}

	private void lockWallet(long memberId) {
		walletMapper.findByMemberIdForUpdate(memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
	}

	private void insertLedger(Long memberId, PointLedger.Type type, Long amount, String refType, Long refId) {
		pointLedgerMapper.insert(PointLedger.create(memberId, type, amount, refType, refId));
	}

	private void validateAmount(Long amount) {
		if (amount == null || amount <= 0) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "금액은 0보다 커야 합니다.", "amount");
		}
	}

	private void ensureUpdated(int updatedRows) {
		if (updatedRows == 0) {
			throw new BusinessException(ErrorCode.WALLET_NOT_FOUND);
		}
	}
}
