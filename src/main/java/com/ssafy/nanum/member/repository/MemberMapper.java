package com.ssafy.nanum.member.repository;

import com.ssafy.nanum.member.domain.Member;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface MemberMapper {

	int insert(Member member);

	Optional<Member> findByEmail(String email);

	Optional<Member> findById(Long memberId);

	Optional<String> findPaymentCustomerKey(Long memberId);

	List<Member> listByIds(@Param("ids") Collection<Long> ids);

	boolean existsByEmail(String email);

	boolean existsByNickname(String nickname);

	int updateProfile(
		@Param("memberId") Long memberId,
		@Param("nickname") String nickname,
		@Param("profileImageUrl") String profileImageUrl
	);

	int updateStatus(
		@Param("memberId") Long memberId,
		@Param("status") Member.Status status
	);

	int updateLastLoginAt(Long memberId);

	int updatePaymentCustomerKeyIfAbsent(
		@Param("memberId") Long memberId,
		@Param("paymentCustomerKey") String paymentCustomerKey
	);

	int increaseTemperature(
		@Param("memberId") Long memberId,
		@Param("delta") java.math.BigDecimal delta
	);
}
