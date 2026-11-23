package com.ssafy.nanum.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.nanum.global.config.properties.JwtProperties;
import com.ssafy.nanum.global.security.UserPrincipal;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

	private final JwtProvider jwtProvider = new JwtProvider(new JwtProperties(
		"test-jwt-secret-test-jwt-secret-test-jwt-secret",
		Duration.ofMinutes(30),
		Duration.ofDays(14)
	));

	@Test
	void createsParsesAndClassifiesTokens() {
		UserPrincipal principal = new UserPrincipal(1L, "user@example.com", "USER", "ACTIVE");

		String accessToken = jwtProvider.createAccessToken(principal);
		String refreshToken = jwtProvider.createRefreshToken(principal);

		assertThat(jwtProvider.isAccessToken(accessToken)).isTrue();
		assertThat(jwtProvider.isRefreshToken(accessToken)).isFalse();
		assertThat(jwtProvider.isRefreshToken(refreshToken)).isTrue();
		assertThat(jwtProvider.isAccessToken(refreshToken)).isFalse();
		assertThat(jwtProvider.parse(accessToken).memberId()).isEqualTo(1L);
		assertThat(jwtProvider.parse(accessToken).email()).isEqualTo("user@example.com");
	}
}
