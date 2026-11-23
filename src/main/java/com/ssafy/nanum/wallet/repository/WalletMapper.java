package com.ssafy.nanum.wallet.repository;

import com.ssafy.nanum.wallet.domain.Wallet;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface WalletMapper {

	Optional<Wallet> findByMemberId(@Param("memberId") Long memberId);

	Optional<Wallet> findByMemberIdForUpdate(@Param("memberId") Long memberId);

	int insertWallet(@Param("memberId") Long memberId);

	int deposit(@Param("memberId") Long memberId, @Param("amount") Long amount);

	int deduct(@Param("memberId") Long memberId, @Param("amount") Long amount);

	int restore(@Param("memberId") Long memberId, @Param("amount") Long amount);

	int settleToSeller(
		@Param("buyerId") Long buyerId,
		@Param("sellerId") Long sellerId,
		@Param("amount") Long amount
	);
}
