package com.ssafy.nanum.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.wallet.service.WalletChargeService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WalletChargeIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;
	private final WalletChargeService walletChargeService;

	@Autowired
	WalletChargeIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider,
		JdbcTemplate jdbcTemplate,
		WalletChargeService walletChargeService
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.jdbcTemplate = jdbcTemplate;
		this.walletChargeService = walletChargeService;
	}

	@Test
	void prepareAndConfirmChargeDepositsPointOnce() throws Exception {
		TestMember member = accessMember("charge");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();
		assertThat(ready.get("customerKey").asText()).startsWith("mc_");

		confirm(member.token(), orderId, "payment-key-" + orderId, 10_000L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.available").value(10_000))
			.andExpect(jsonPath("$.held").value(0));

		mockMvc.perform(get("/api/wallet/me/ledger")
				.header("Authorization", bearer(member.token())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].type").value("DEPOSIT"))
			.andExpect(jsonPath("$.content[0].amount").value(10_000))
			.andExpect(jsonPath("$.content[0].signedAmount").value(10_000))
			.andExpect(jsonPath("$.content[0].direction").value("IN"));

		confirm(member.token(), orderId, "payment-key-" + orderId, 10_000L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.available").value(10_000));

		Integer ledgerCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM point_ledger WHERE member_id = ? AND type = 'DEPOSIT'",
			Integer.class,
			member.memberId()
		);
		String status = jdbcTemplate.queryForObject(
			"SELECT status FROM wallet_charge WHERE pg_order_id = ?",
			String.class,
			orderId
		);
		assertThat(ledgerCount).isEqualTo(1);
		assertThat(status).isEqualTo("APPROVED");
		assertThat(idempotencyKey(orderId)).startsWith("wallet-charge-confirm-");
	}

	@Test
	void confirmRejectsAmountMismatchBeforeDeposit() throws Exception {
		TestMember member = accessMember("charge-mismatch");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();

		confirm(member.token(), orderId, "payment-key-" + orderId, 9_000L)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CHARGE_AMOUNT_MISMATCH"));

		Integer walletCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM wallet WHERE member_id = ?",
			Integer.class,
			member.memberId()
		);
		assertThat(walletCount).isEqualTo(1);
	}

	@Test
	void prepareReusesStableRandomCustomerKeyPerMember() throws Exception {
		TestMember member = accessMember("charge-customer-key");

		JsonNode first = prepare(member.token(), 10_000L);
		JsonNode second = prepare(member.token(), 20_000L);

		assertThat(first.get("customerKey").asText()).startsWith("mc_");
		assertThat(second.get("customerKey").asText()).isEqualTo(first.get("customerKey").asText());
		assertThat(first.get("customerKey").asText()).isNotEqualTo("member-" + member.memberId());
	}

	@Test
	void confirmRejectsOtherMembersChargeOrder() throws Exception {
		TestMember owner = accessMember("charge-owner");
		TestMember attacker = accessMember("charge-attacker");
		JsonNode ready = prepare(owner.token(), 10_000L);
		String orderId = ready.get("orderId").asText();

		confirm(attacker.token(), orderId, "payment-key-" + orderId, 10_000L)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("CHARGE_NOT_FOUND"));

		assertThat(walletCount(owner.memberId())).isEqualTo(1);
		assertThat(walletCount(attacker.memberId())).isEqualTo(1);
	}

	@Test
	void confirmRejectsDifferentPaymentKeyAfterApprovalWithoutDoubleDeposit() throws Exception {
		TestMember member = accessMember("charge-different-key");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();

		confirm(member.token(), orderId, "payment-key-" + orderId, 10_000L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.available").value(10_000));

		confirm(member.token(), orderId, "other-payment-key", 10_000L)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CHARGE_INVALID_STATE"));

		assertThat(depositLedgerCount(member.memberId())).isEqualTo(1);
		assertThat(walletAvailable(member.memberId())).isEqualTo(10_000L);
	}

	@Test
	void confirmMarksFailedWhenPgApprovalFails() throws Exception {
		TestMember member = accessMember("charge-pg-fail");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();

		confirm(member.token(), orderId, "FAIL", 10_000L)
			.andExpect(status().isPaymentRequired())
			.andExpect(jsonPath("$.code").value("CHARGE_FAILED"));

		String chargeStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM wallet_charge WHERE pg_order_id = ?",
			String.class,
			orderId
		);
		assertThat(chargeStatus).isEqualTo("FAILED");
		assertThat(walletCount(member.memberId())).isEqualTo(1);
		assertThat(depositLedgerCount(member.memberId())).isZero();
	}

	@Test
	void legacyChargeEndpointCreatesChargeAndDepositsPoint() throws Exception {
		TestMember member = accessMember("legacy-charge");

		mockMvc.perform(post("/api/wallet/charge")
				.header("Authorization", bearer(member.token()))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of("amount", 7_000L))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.available").value(7_000))
			.andExpect(jsonPath("$.held").value(0));

		Integer chargeCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM wallet_charge WHERE member_id = ? AND status = 'APPROVED'",
			Integer.class,
			member.memberId()
		);
		assertThat(chargeCount).isEqualTo(1);
		assertThat(depositLedgerCount(member.memberId())).isEqualTo(1);
	}

	@Test
	void tossWebhookReconcilesApprovedOrderIdempotently() throws Exception {
		TestMember member = accessMember("charge-webhook");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();
		String paymentKey = "payment-key-" + orderId;

		confirm(member.token(), orderId, paymentKey, 10_000L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.available").value(10_000));

		mockMvc.perform(post("/api/payments/webhooks/toss")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of(
					"eventType", "PAYMENT_STATUS_CHANGED",
					"data", Map.of(
						"orderId", orderId,
						"paymentKey", paymentKey,
						"status", "DONE",
						"totalAmount", 10_000L
					)
				))))
			.andExpect(status().isOk());

		assertThat(walletAvailable(member.memberId())).isEqualTo(10_000L);
		assertThat(depositLedgerCount(member.memberId())).isEqualTo(1);
	}

	@Test
	void recoverySchedulerExpiresOldReadyChargeWithoutDeposit() throws Exception {
		TestMember member = accessMember("charge-expire");
		JsonNode ready = prepare(member.token(), 10_000L);
		String orderId = ready.get("orderId").asText();
		jdbcTemplate.update(
			"UPDATE wallet_charge SET requested_at = DATE_SUB(NOW(), INTERVAL 31 MINUTE), updated_at = DATE_SUB(NOW(), INTERVAL 3 MINUTE) WHERE pg_order_id = ?",
			orderId
		);

		int recovered = walletChargeService.reconcileRecoverableCharges();

		assertThat(recovered).isEqualTo(1);
		assertThat(chargeStatus(orderId)).isEqualTo("EXPIRED");
		assertThat(walletCount(member.memberId())).isEqualTo(1);
		assertThat(depositLedgerCount(member.memberId())).isZero();
	}

	@Test
	void prepareRequiresAuthentication() throws Exception {
		mockMvc.perform(post("/api/wallet/charges")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of("amount", 10_000L))))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void prepareRejectsInvalidAmount() throws Exception {
		TestMember member = accessMember("charge-invalid-amount");

		mockMvc.perform(post("/api/wallet/charges")
				.header("Authorization", bearer(member.token()))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of("amount", 0L))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	private JsonNode prepare(String token, long amount) throws Exception {
		String response = mockMvc.perform(post("/api/wallet/charges")
				.header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of("amount", amount))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.orderId").exists())
			.andExpect(jsonPath("$.pgProvider").value("MOCK"))
			.andReturn()
			.getResponse()
			.getContentAsString();
		return objectMapper.readTree(response);
	}

	private org.springframework.test.web.servlet.ResultActions confirm(
		String token,
		String orderId,
		String paymentKey,
		long amount
	) throws Exception {
		return mockMvc.perform(post("/api/wallet/charges/confirm")
			.header("Authorization", bearer(token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsBytes(Map.of(
				"orderId", orderId,
				"paymentKey", paymentKey,
				"amount", amount
			))));
	}

	private int walletCount(long memberId) {
		return jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM wallet WHERE member_id = ?",
			Integer.class,
			memberId
		);
	}

	private String chargeStatus(String orderId) {
		return jdbcTemplate.queryForObject(
			"SELECT status FROM wallet_charge WHERE pg_order_id = ?",
			String.class,
			orderId
		);
	}

	private String idempotencyKey(String orderId) {
		return jdbcTemplate.queryForObject(
			"SELECT idempotency_key FROM wallet_charge WHERE pg_order_id = ?",
			String.class,
			orderId
		);
	}

	private long walletAvailable(long memberId) {
		return jdbcTemplate.queryForObject(
			"SELECT available FROM wallet WHERE member_id = ?",
			Long.class,
			memberId
		);
	}

	private int depositLedgerCount(long memberId) {
		return jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM point_ledger WHERE member_id = ? AND type = 'DEPOSIT'",
			Integer.class,
			memberId
		);
	}

	private TestMember accessMember(String prefix) {
		Member member = memberService.create(
			uniqueEmail(prefix),
			passwordEncoder.encode("password123"),
			uniqueNickname(prefix)
		);
		String token = jwtProvider.createAccessToken(new UserPrincipal(
			member.getMemberId(),
			member.getEmail(),
			member.getRole().name(),
			member.getStatus().name()
		));
		return new TestMember(member.getMemberId(), token);
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + System.nanoTime() + "@example.com";
	}

	private String uniqueNickname(String prefix) {
		return prefix + "-" + System.nanoTime();
	}

	private record TestMember(Long memberId, String token) {
	}
}
