package com.ssafy.nanum.wallet.repository;

import com.ssafy.nanum.wallet.domain.PointLedger;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PointLedgerMapper {

	int insert(PointLedger ledger);

	List<PointLedger> listByMember(
		@Param("memberId") Long memberId,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByMember(@Param("memberId") Long memberId);
}
