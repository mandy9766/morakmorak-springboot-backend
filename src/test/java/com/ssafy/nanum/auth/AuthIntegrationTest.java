package com.ssafy.nanum.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.repository.MemberMapper;
import com.ssafy.nanum.member.service.MemberService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthIntegrationTest.AdminProbeConfig.class)
@ExtendWith(SpringExtension.class)
class AuthIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final MemberService memberService;
	private final MemberMapper memberMapper;
	private final PasswordEncoder passwordEncoder;

	@Autowired
	AuthIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		MemberService memberService,
		MemberMapper memberMapper,
		PasswordEncoder passwordEncoder
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.memberService = memberService;
		this.memberMapper = memberMapper;
		this.passwordEncoder = passwordEncoder;
	}

	@Test
	void signupLoginAndAccessProtectedApi() throws Exception {
		String email = uniqueEmail("member");

		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of(
					"email", email,
					"password", "password123",
					"nickname", uniqueNickname("member")
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.email").value(email));

		mockMvc.perform(get("/api/members/me"))
			.andExpect(status().isUnauthorized());

		String accessToken = login(email, "password123").get("accessToken").asText();

		mockMvc.perform(get("/api/members/me")
				.header("Authorization", bearer(accessToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void suspendedMemberIsBlockedWithExistingToken() throws Exception {
		String email = uniqueEmail("suspended");
		Member member = memberService.create(email, passwordEncoder.encode("password123"), uniqueNickname("suspended"));
		String accessToken = login(email, "password123").get("accessToken").asText();

		memberService.updateStatus(member.getMemberId(), Member.Status.SUSPENDED);

		mockMvc.perform(get("/api/members/me")
				.header("Authorization", bearer(accessToken)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("MEMBER_NOT_ACTIVE"));
	}

	@Test
	void adminApiRequiresAdminRoleAndPreAuthorizeWorks() throws Exception {
		String userEmail = uniqueEmail("user");
		memberService.create(userEmail, passwordEncoder.encode("password123"), uniqueNickname("user"));
		String userToken = login(userEmail, "password123").get("accessToken").asText();

		String adminEmail = uniqueEmail("admin");
		Member admin = Member.createAdmin(adminEmail, passwordEncoder.encode("password123"), uniqueNickname("admin"));
		memberMapper.insert(admin);
		String adminToken = login(adminEmail, "password123").get("accessToken").asText();

		mockMvc.perform(get("/api/admin/probe")
				.header("Authorization", bearer(userToken)))
			.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/admin/probe")
				.header("Authorization", bearer(adminToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.ok").value(true));
	}

	private JsonNode login(String email, String password) throws Exception {
		String response = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of(
					"email", email,
					"password", password
				))))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return objectMapper.readTree(response);
	}

	private String json(Object value) throws Exception {
		return objectMapper.writeValueAsString(value);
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

	@TestConfiguration
	static class AdminProbeConfig {

		@RestController
		static class AdminProbeController {

			@GetMapping("/api/admin/probe")
			@PreAuthorize("hasRole('ADMIN')")
			Map<String, Boolean> probe() {
				return Map.of("ok", true);
			}
		}
	}
}
