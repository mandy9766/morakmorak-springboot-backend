package com.ssafy.nanum.payment.infrastructure;

import com.ssafy.nanum.payment.application.dto.MyPaymentResponse;
import com.ssafy.nanum.payment.domain.Payment;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface PaymentQueryMapper {

	List<MyPaymentResponse> listByMember(
		@Param("memberId") Long memberId,
		@Param("role") String role,
		@Param("status") Payment.Status status,
		@Param("limit") int limit,
		@Param("offset") int offset
	);

	long countByMember(
		@Param("memberId") Long memberId,
		@Param("role") String role,
		@Param("status") Payment.Status status
	);
}
