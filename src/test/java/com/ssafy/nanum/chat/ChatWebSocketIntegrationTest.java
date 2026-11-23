package com.ssafy.nanum.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.chat.dto.ChatMessageResponse;
import com.ssafy.nanum.chat.dto.ChatRoomResponse;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.Transport;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChatWebSocketIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;

	@LocalServerPort
	private int port;

	@Autowired
	ChatWebSocketIntegrationTest(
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
	void sockJsStompChatBroadcastsMessage() throws Exception {
		TestMember owner = member("ws-owner");
		TestMember receiver = member("ws-receiver");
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

		WebSocketStompClient stompClient = stompClient();
		StompSession receiverSession = connect(stompClient, receiver.token());
		StompSession ownerSession = connect(stompClient, owner.token());

		BlockingQueue<ChatRoomResponse> ownerRoomUpdates = new LinkedBlockingQueue<>();
		ownerSession.subscribe("/topic/members/" + owner.memberId() + "/chat-rooms", new StompFrameHandler() {
			@Override
			public Type getPayloadType(StompHeaders headers) {
				return ChatRoomResponse.class;
			}

			@Override
			public void handleFrame(StompHeaders headers, Object payload) {
				ownerRoomUpdates.add((ChatRoomResponse) payload);
			}
		});

		BlockingQueue<ChatMessageResponse> messages = new LinkedBlockingQueue<>();
		receiverSession.subscribe("/topic/chat/" + chatRoomId, new StompFrameHandler() {
			@Override
			public Type getPayloadType(StompHeaders headers) {
				return ChatMessageResponse.class;
			}

			@Override
			public void handleFrame(StompHeaders headers, Object payload) {
				messages.add((ChatMessageResponse) payload);
			}
		});
		Thread.sleep(300);

		StompHeaders sendHeaders = new StompHeaders();
		sendHeaders.setDestination("/app/chat/" + chatRoomId);
		sendHeaders.setContentType(MimeTypeUtils.APPLICATION_JSON);
		receiverSession.send(sendHeaders, Map.of("content", "SockJS 실시간 메시지"));

		ChatMessageResponse received = messages.poll(5, TimeUnit.SECONDS);
		ChatRoomResponse ownerRoomUpdate = ownerRoomUpdates.poll(5, TimeUnit.SECONDS);
		receiverSession.disconnect();
		ownerSession.disconnect();
		stompClient.stop();

		assertThat(received).isNotNull();
		assertThat(received.content()).isEqualTo("SockJS 실시간 메시지");
		assertThat(received.senderId()).isEqualTo(receiver.memberId());
		assertThat(received.messageType()).isEqualTo("TEXT");
		assertThat(ownerRoomUpdate).isNotNull();
		assertThat(ownerRoomUpdate.chatRoomId()).isEqualTo(chatRoomId);
		assertThat(ownerRoomUpdate.lastMessageContent()).isEqualTo("SockJS 실시간 메시지");
		assertThat(ownerRoomUpdate.unreadCount()).isEqualTo(2);
	}

	private StompSession connect(WebSocketStompClient stompClient, String token) throws Exception {
		StompHeaders connectHeaders = new StompHeaders();
		connectHeaders.add("Authorization", bearer(token));
		return stompClient.connectAsync(
				"ws://localhost:" + port + "/ws-stomp",
				new WebSocketHttpHeaders(),
				connectHeaders,
				new StompSessionHandlerAdapter() {
				}
			)
			.get(5, TimeUnit.SECONDS);
	}

	private WebSocketStompClient stompClient() {
		List<Transport> transports = List.of(new WebSocketTransport(new StandardWebSocketClient()));
		WebSocketStompClient stompClient = new WebSocketStompClient(new SockJsClient(transports));
		stompClient.setMessageConverter(new JacksonJsonMessageConverter());
		stompClient.setReceiptTimeLimit(Duration.ofSeconds(5).toMillis());
		return stompClient;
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
					"title", "SockJS 채팅 테스트 나눔글",
					"content", "SockJS 채팅 테스트 내용",
					"tradeType", "DONATION",
					"category", "기타",
					"location", "강남구"
				)))
				.file(image("chat-ws.png"))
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
