package com.ssafy.nanum.chat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.chat.dto.ChatLocationRequest;
import com.ssafy.nanum.chat.dto.ChatMessageRequest;
import com.ssafy.nanum.chat.service.MessageService;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.math.BigDecimal;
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
class ChatIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;
	private final MessageService messageService;

	@Autowired
	ChatIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider,
		JdbcTemplate jdbcTemplate,
		MessageService messageService
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.jdbcTemplate = jdbcTemplate;
		this.messageService = messageService;
	}

	@Test
	void chatRoomMessagesReadAndParticipantGuardWork() throws Exception {
		TestMember owner = member("chat-owner");
		TestMember receiver = member("chat-receiver");
		TestMember outsider = member("chat-outsider");
		long postId = createDonationPost(owner.token());
		long applicationId = apply(postId, receiver.token());

		mockMvc.perform(post("/api/posts/{postId}/share-applications/{applicationId}/select", postId, applicationId)
				.header("Authorization", bearer(owner.token())))
			.andExpect(status().isNoContent());

		long chatRoomId = jdbcTemplate.queryForObject(
			"SELECT cr.chat_room_id FROM chat_room cr INNER JOIN trade t ON t.trade_id = cr.trade_id WHERE t.post_id = ?",
			Long.class,
			postId
		);

			mockMvc.perform(get("/api/chat-rooms")
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].chatRoomId").value(chatRoomId))
				.andExpect(jsonPath("$[0].unreadCount").value(1));

			mockMvc.perform(get("/api/chat-rooms/{chatRoomId}", chatRoomId)
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.chatRoomId").value(chatRoomId))
				.andExpect(jsonPath("$.counterpart.memberId").value(owner.memberId()))
				.andExpect(jsonPath("$.unreadCount").value(1));

			mockMvc.perform(get("/api/chat-rooms/{chatRoomId}", chatRoomId)
					.header("Authorization", bearer(outsider.token())))
				.andExpect(status().isForbidden());

		messageService.sendText(chatRoomId, owner.memberId(), "안녕하세요. 내일 전달 가능해요.");
		Long latestMessageId = jdbcTemplate.queryForObject(
			"SELECT MAX(message_id) FROM message WHERE chat_room_id = ?",
			Long.class,
			chatRoomId
		);

		mockMvc.perform(get("/api/chat-rooms/{chatRoomId}/messages", chatRoomId)
				.header("Authorization", bearer(receiver.token())))
			.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].messageType").value("SYSTEM"))
				.andExpect(jsonPath("$[1].content").value("안녕하세요. 내일 전달 가능해요."))
				.andExpect(jsonPath("$[1].mine").value(false));

			mockMvc.perform(get("/api/chat-rooms/{chatRoomId}/messages", chatRoomId)
					.param("cursor", String.valueOf(latestMessageId))
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].messageType").value("SYSTEM"));

			mockMvc.perform(patch("/api/chat-rooms/{chatRoomId}/read", chatRoomId)
					.header("Authorization", bearer(receiver.token()))
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of("lastReadMessageId", latestMessageId))))
				.andExpect(status().isNoContent());

			mockMvc.perform(get("/api/chat-rooms")
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].unreadCount").value(0));

			messageService.sendText(chatRoomId, owner.memberId(), "새 메시지 1");
			messageService.sendText(chatRoomId, owner.memberId(), "새 메시지 2");

			mockMvc.perform(get("/api/chat-rooms/{chatRoomId}/messages", chatRoomId)
					.param("fromLastRead", "true")
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].content").value("새 메시지 1"))
				.andExpect(jsonPath("$[1].content").value("새 메시지 2"));

			mockMvc.perform(patch("/api/chat-rooms/{chatRoomId}/read", chatRoomId)
					.header("Authorization", bearer(receiver.token()))
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of("lastReadMessageId", latestMessageId + 9999))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.field").value("lastReadMessageId"));

			mockMvc.perform(patch("/api/posts/{postId}/share/complete", postId)
					.header("Authorization", bearer(receiver.token())))
				.andExpect(status().isNoContent());

		assertThatThrownBy(() -> messageService.sendText(chatRoomId, owner.memberId(), "완료 후 메시지"))
			.isInstanceOf(BusinessException.class)
			.hasMessage("종료된 채팅방입니다.");
	}

	@Test
	void locationMessageCanBeSavedAndListed() throws Exception {
		TestMember owner = member("chat-location-owner");
		TestMember receiver = member("chat-location-receiver");
		long postId = createDonationPost(owner.token());
		long applicationId = apply(postId, receiver.token());

		mockMvc.perform(post("/api/posts/{postId}/share-applications/{applicationId}/select", postId, applicationId)
				.header("Authorization", bearer(owner.token())))
			.andExpect(status().isNoContent());

		long chatRoomId = jdbcTemplate.queryForObject(
			"SELECT cr.chat_room_id FROM chat_room cr INNER JOIN trade t ON t.trade_id = cr.trade_id WHERE t.post_id = ?",
			Long.class,
			postId
		);

		messageService.send(chatRoomId, owner.memberId(), new ChatMessageRequest(
			"강남역 2번 출구",
			"LOCATION",
			new ChatLocationRequest(
				"강남역 2번 출구",
				"서울 강남구 강남대로 396",
				new BigDecimal("37.4979000"),
				new BigDecimal("127.0276000"),
				"KAKAO",
				"place-1"
			)
		));

		mockMvc.perform(get("/api/chat-rooms/{chatRoomId}/messages", chatRoomId)
				.header("Authorization", bearer(receiver.token())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[1].messageType").value("LOCATION"))
			.andExpect(jsonPath("$[1].content").value("강남역 2번 출구"))
			.andExpect(jsonPath("$[1].location.name").value("강남역 2번 출구"))
			.andExpect(jsonPath("$[1].location.address").value("서울 강남구 강남대로 396"))
			.andExpect(jsonPath("$[1].location.latitude").value(37.4979000))
			.andExpect(jsonPath("$[1].location.longitude").value(127.0276000));

		mockMvc.perform(get("/api/chat-rooms")
				.header("Authorization", bearer(receiver.token())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].lastMessageContent").value("장소를 공유했어요"));
	}

	private TestMember member(String prefix) {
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

	private long createDonationPost(String token) throws Exception {
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(Map.of(
					"title", "채팅 테스트 나눔글",
					"content", "채팅 테스트 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("chat.png"))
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
