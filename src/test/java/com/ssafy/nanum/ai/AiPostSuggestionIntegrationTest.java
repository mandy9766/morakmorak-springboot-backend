package com.ssafy.nanum.ai;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.ai.provider=mock")
class AiPostSuggestionIntegrationTest {

	private final MockMvc mockMvc;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;

	@Autowired
	AiPostSuggestionIntegrationTest(
		MockMvc mockMvc,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider
	) {
		this.mockMvc = mockMvc;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
	}

	@Test
	void suggestWithMockProviderReturnsDraft() throws Exception {
		mockMvc.perform(multipart("/api/posts/ai-suggestions")
				.file(image("product.png", MediaType.IMAGE_PNG_VALUE))
				.file(text("itemName", "아이패드"))
				.file(text("usedPeriod", "3개월 사용"))
				.file(text("condition", "사용감 적음(A급)"))
				.file(text("accessories", "박스, 충전기 포함"))
				.file(text("purchasePrice", "329,000원"))
				.file(text("tradeMethod", "강남역 직거래"))
				.file(text("keywords", "무선 이어폰 박스 있음"))
				.header("Authorization", bearer(accessToken("ai-suggest-user"))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value(org.hamcrest.Matchers.containsString("아이패드")))
			.andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.containsString("📦 상태 정보")))
			.andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.containsString("🤝 거래 방식")))
			.andExpect(jsonPath("$.category").value("기타"))
			.andExpect(jsonPath("$.tradeType").value("AUCTION"))
			.andExpect(jsonPath("$.generated").value(false));
	}

	@Test
	void suggestRequiresAuthentication() throws Exception {
		mockMvc.perform(multipart("/api/posts/ai-suggestions")
				.file(image("product.png", MediaType.IMAGE_PNG_VALUE)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void rejectUnsupportedImageTypeBeforeAiCall() throws Exception {
		mockMvc.perform(multipart("/api/posts/ai-suggestions")
				.file(image("product.gif", MediaType.IMAGE_GIF_VALUE))
				.header("Authorization", bearer(accessToken("ai-invalid-image-user"))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_IMAGE_TYPE"));
	}

	private MockMultipartFile image(String fileName, String contentType) {
		return new MockMultipartFile("images", fileName, contentType, "image".getBytes(StandardCharsets.UTF_8));
	}

	private MockMultipartFile text(String name, String value) {
		return new MockMultipartFile(name, "", MediaType.TEXT_PLAIN_VALUE, value.getBytes(StandardCharsets.UTF_8));
	}

	private String accessToken(String prefix) {
		Member member = memberService.create(
			prefix + "-" + System.nanoTime() + "@example.com",
			passwordEncoder.encode("password123"),
			prefix + "-" + System.nanoTime()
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
}
