package com.ssafy.nanum.donation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DonationTradeIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;

	@Autowired
	DonationTradeIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider,
		JdbcTemplate jdbcTemplate
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.jdbcTemplate = jdbcTemplate;
	}

	@Test
	void selectApplicantCreatesTradeChatRoomAndCompletingDonationUpdatesTemperature() throws Exception {
		String ownerToken = accessToken("donation-owner");
		String selectedToken = accessToken("donation-selected");
		String rejectedToken = accessToken("donation-rejected");
		long postId = createDonationPost(ownerToken);
		long selectedApplicationId = apply(postId, selectedToken, "제가 꼭 필요해요");
		long rejectedApplicationId = apply(postId, rejectedToken);
		Long ownerId = jdbcTemplate.queryForObject("SELECT member_id FROM post WHERE post_id = ?", Long.class, postId);
		Integer appliedNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE member_id = ? AND type = 'DONATION_APPLIED' AND target_post_id = ?",
			Integer.class,
			ownerId,
			postId
		);

		assertThat(appliedNotificationCount).isEqualTo(2);

		mockMvc.perform(post("/api/posts/{postId}/share-applications/{applicationId}/select", postId, selectedApplicationId)
				.header("Authorization", bearer(ownerToken)))
			.andExpect(status().isNoContent());

		Map<String, Object> selectedCandidate = jdbcTemplate.queryForMap(
			"SELECT status FROM donation_candidate WHERE candidate_id = ?",
			selectedApplicationId
		);
		Map<String, Object> rejectedCandidate = jdbcTemplate.queryForMap(
			"SELECT status FROM donation_candidate WHERE candidate_id = ?",
			rejectedApplicationId
		);
		Map<String, Object> trade = jdbcTemplate.queryForMap(
			"SELECT trade_id, status, final_price FROM trade WHERE post_id = ?",
			postId
		);
		String postStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);
		Integer chatRoomCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM chat_room WHERE trade_id = ?",
			Integer.class,
			trade.get("trade_id")
		);
		Integer startMessageCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM message m
			INNER JOIN chat_room cr ON cr.chat_room_id = m.chat_room_id
			WHERE cr.trade_id = ?
				AND m.content = '거래가 시작되었어요.'
			""",
			Integer.class,
			trade.get("trade_id")
		);
		Integer selectedNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'DONATION_SELECTED' AND target_post_id = ?",
			Integer.class,
			postId
		);
		String selectedMessage = jdbcTemplate.queryForObject(
			"SELECT message FROM donation_candidate WHERE candidate_id = ?",
			String.class,
			selectedApplicationId
		);

		assertThat(selectedCandidate.get("status")).isEqualTo("SELECTED");
		assertThat(rejectedCandidate.get("status")).isEqualTo("REJECTED");
		assertThat(selectedMessage).isEqualTo("제가 꼭 필요해요");
		assertThat(postStatus).isEqualTo("RESERVED");
		assertThat(trade.get("status")).isEqualTo("IN_TRADE");
		assertThat(trade.get("final_price")).isEqualTo(0L);
		assertThat(chatRoomCount).isEqualTo(1);
		assertThat(startMessageCount).isEqualTo(1);
		assertThat(selectedNotificationCount).isEqualTo(1);

		mockMvc.perform(get("/api/posts/{postId}", postId)
				.header("Authorization", bearer(selectedToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.chatRoomId").isNumber());

		String rejectedDetail = mockMvc.perform(get("/api/posts/{postId}", postId)
				.header("Authorization", bearer(rejectedToken)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		assertThat(objectMapper.readTree(rejectedDetail).get("chatRoomId").isNull()).isTrue();

		mockMvc.perform(patch("/api/posts/{postId}/share/complete", postId)
				.header("Authorization", bearer(selectedToken)))
			.andExpect(status().isNoContent());

		String completedPostStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);
		String completedTradeStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM trade WHERE post_id = ?",
			String.class,
			postId
		);
		Integer temperatureHistoryCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM temperature_history WHERE trade_id = ?",
			Integer.class,
			trade.get("trade_id")
		);
		Integer completedRoomCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM chat_room WHERE trade_id = ? AND status = 'COMPLETED'",
			Integer.class,
			trade.get("trade_id")
		);
		Integer completeMessageCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM message m
			INNER JOIN chat_room cr ON cr.chat_room_id = m.chat_room_id
			WHERE cr.trade_id = ?
				AND m.content = '거래가 완료되었어요.'
			""",
			Integer.class,
			trade.get("trade_id")
		);

		assertThat(completedPostStatus).isEqualTo("COMPLETED");
		assertThat(completedTradeStatus).isEqualTo("COMPLETED");
		assertThat(temperatureHistoryCount).isEqualTo(2);
		assertThat(completedRoomCount).isEqualTo(1);
		assertThat(completeMessageCount).isEqualTo(1);

		mockMvc.perform(post("/api/trades/{tradeId}/thanks", trade.get("trade_id"))
				.header("Authorization", bearer(selectedToken))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("content", "잘 나눔해주셔서 감사합니다."))))
			.andExpect(status().isNoContent());

		Integer thanksNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE member_id = ? AND type = 'THANKS_MESSAGE_RECEIVED' AND target_trade_id = ?",
			Integer.class,
			ownerId,
			trade.get("trade_id")
		);

		assertThat(thanksNotificationCount).isEqualTo(1);

		mockMvc.perform(get("/api/members/me/share-applications")
				.header("Authorization", bearer(selectedToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].candidateStatus").value("COMPLETED"))
			.andExpect(jsonPath("$.content[0].message").value("제가 꼭 필요해요"));

		mockMvc.perform(get("/api/members/me/share-applications")
				.header("Authorization", bearer(selectedToken))
				.param("status", "COMPLETED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].candidateStatus").value("COMPLETED"));

		mockMvc.perform(get("/api/members/me/share-applications")
				.header("Authorization", bearer(selectedToken))
				.param("status", "SELECTED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void cancelDonationTradeReopensPostAndWaitingApplicants() throws Exception {
		String ownerToken = accessToken("donation-cancel-owner");
		String selectedToken = accessToken("donation-cancel-selected");
		String waitingToken = accessToken("donation-cancel-waiting");
		long postId = createDonationPost(ownerToken);
		long selectedApplicationId = apply(postId, selectedToken);
		long waitingApplicationId = apply(postId, waitingToken);

		mockMvc.perform(post("/api/posts/{postId}/share-applications/{applicationId}/select", postId, selectedApplicationId)
				.header("Authorization", bearer(ownerToken)))
			.andExpect(status().isNoContent());

		long tradeId = jdbcTemplate.queryForObject(
			"SELECT trade_id FROM trade WHERE post_id = ?",
			Long.class,
			postId
		);

		mockMvc.perform(patch("/api/trades/{tradeId}/cancel", tradeId)
				.header("Authorization", bearer(ownerToken))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of(
					"reason", "SELLER_REQUESTED",
					"detail", "다른 신청자에게 다시 나눔"
				))))
			.andExpect(status().isNoContent());

		String postStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);
		Map<String, Object> selectedCandidate = jdbcTemplate.queryForMap(
			"SELECT status FROM donation_candidate WHERE candidate_id = ?",
			selectedApplicationId
		);
		Map<String, Object> waitingCandidate = jdbcTemplate.queryForMap(
			"SELECT status FROM donation_candidate WHERE candidate_id = ?",
			waitingApplicationId
		);
		Integer waitingCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM donation_candidate WHERE post_id = ? AND status = 'WAITING'",
			Integer.class,
			postId
		);

		assertThat(postStatus).isEqualTo("OPEN");
		assertThat(selectedCandidate.get("status")).isEqualTo("CANCELED");
		assertThat(waitingCandidate.get("status")).isEqualTo("WAITING");
		assertThat(waitingCount).isEqualTo(1);
	}

	@Test
	void applyWithMessageNormalizesAndExposesToOwnerQueue() throws Exception {
		String ownerToken = accessToken("donation-message-owner");
		String applicantToken = accessToken("donation-message-applicant");
		String blankApplicantToken = accessToken("donation-message-blank");
		long postId = createDonationPost(ownerToken);

		long applicationId = apply(postId, applicantToken, "  깨끗이 잘 쓰겠습니다.  ");
		long blankApplicationId = apply(postId, blankApplicantToken, "   ");

		mockMvc.perform(get("/api/posts/{postId}/share-applications", postId)
				.header("Authorization", bearer(ownerToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].applicationId").value(applicationId))
			.andExpect(jsonPath("$[0].message").value("깨끗이 잘 쓰겠습니다."))
			.andExpect(jsonPath("$[1].applicationId").value(blankApplicationId))
			.andExpect(jsonPath("$[1].message").doesNotExist());

		String storedMessage = jdbcTemplate.queryForObject(
			"SELECT message FROM donation_candidate WHERE candidate_id = ?",
			String.class,
			applicationId
		);
		assertThat(storedMessage).isEqualTo("깨끗이 잘 쓰겠습니다.");
	}

	@Test
	void applyRejectsMessageOverThreeHundredCharacters() throws Exception {
		String ownerToken = accessToken("donation-long-owner");
		String applicantToken = accessToken("donation-long-applicant");
		long postId = createDonationPost(ownerToken);
		String message = "가".repeat(301);

		mockMvc.perform(post("/api/posts/{postId}/share-applications", postId)
				.header("Authorization", bearer(applicantToken))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("message", message))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.field").value("message"));
	}

	private long createDonationPost(String token) throws Exception {
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "나눔 선택 글",
					"content", "나눔 선택 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("donation.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return objectMapper.readTree(response).get("postId").asLong();
	}

	private long apply(long postId, String token) throws Exception {
		String response = mockMvc.perform(post("/api/posts/{postId}/share-applications", postId)
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return objectMapper.readTree(response).get("applicationId").asLong();
	}

	private long apply(long postId, String token, String message) throws Exception {
		String response = mockMvc.perform(post("/api/posts/{postId}/share-applications", postId)
				.header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("message", message))))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		return objectMapper.readTree(response).get("applicationId").asLong();
	}

	private MockMultipartFile metadata(Map<String, Object> value) throws Exception {
		return new MockMultipartFile(
			"metadata",
			"metadata.json",
			MediaType.APPLICATION_JSON_VALUE,
			objectMapper.writeValueAsBytes(value)
		);
	}

	private MockMultipartFile image(String fileName) {
		return new MockMultipartFile("images", fileName, MediaType.IMAGE_PNG_VALUE, "image".getBytes(StandardCharsets.UTF_8));
	}

	private String json(Object value) throws Exception {
		return objectMapper.writeValueAsString(value);
	}

	private String accessToken(String prefix) {
		Member member = memberService.create(
			uniqueEmail(prefix),
			passwordEncoder.encode("password123"),
			uniqueNickname(prefix)
		);
		return jwtProvider.createAccessToken(new UserPrincipal(
			member.getMemberId(),
			member.getEmail(),
			member.getRole().name(),
			member.getStatus().name()
		));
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
}
