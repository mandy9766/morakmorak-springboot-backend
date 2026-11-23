package com.ssafy.nanum.global.security.jwt;

import com.ssafy.nanum.global.config.properties.JwtProperties;
import com.ssafy.nanum.global.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtProvider {

	private static final String CLAIM_EMAIL = "email";
	private static final String CLAIM_ROLE = "role";
	private static final String CLAIM_STATUS = "status";
	private static final String CLAIM_TOKEN_TYPE = "tokenType";
	private static final String TOKEN_TYPE_ACCESS = "access";
	private static final String TOKEN_TYPE_REFRESH = "refresh";

	private final JwtProperties properties;
	private final SecretKey secretKey;

	public JwtProvider(JwtProperties properties) {
		this.properties = properties;
		this.secretKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
	}

	public String createAccessToken(UserPrincipal principal) {
		return createToken(principal, properties.accessValidity(), TOKEN_TYPE_ACCESS);
	}

	public String createRefreshToken(UserPrincipal principal) {
		return createToken(principal, properties.refreshValidity(), TOKEN_TYPE_REFRESH);
	}

	public UserPrincipal parse(String token) {
		Claims claims = parseClaims(token);

		return new UserPrincipal(
			Long.valueOf(claims.getSubject()),
			claims.get(CLAIM_EMAIL, String.class),
			claims.get(CLAIM_ROLE, String.class),
			claims.get(CLAIM_STATUS, String.class)
		);
	}

	public boolean isValid(String token) {
		try {
			parse(token);
			return true;
		} catch (JwtException | IllegalArgumentException exception) {
			return false;
		}
	}

	public boolean isRefreshToken(String token) {
		try {
			return TOKEN_TYPE_REFRESH.equals(parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class));
		} catch (JwtException | IllegalArgumentException exception) {
			return false;
		}
	}

	public boolean isAccessToken(String token) {
		try {
			return TOKEN_TYPE_ACCESS.equals(parseClaims(token).get(CLAIM_TOKEN_TYPE, String.class));
		} catch (JwtException | IllegalArgumentException exception) {
			return false;
		}
	}

	private Claims parseClaims(String token) {
		return Jwts.parser()
			.verifyWith(secretKey)
			.build()
			.parseSignedClaims(token)
			.getPayload();
	}

	private String createToken(UserPrincipal principal, java.time.Duration validity, String tokenType) {
		Instant now = Instant.now();
		return Jwts.builder()
			.subject(String.valueOf(principal.memberId()))
			.claim(CLAIM_EMAIL, principal.email())
			.claim(CLAIM_ROLE, principal.role())
			.claim(CLAIM_STATUS, principal.status())
			.claim(CLAIM_TOKEN_TYPE, tokenType)
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(validity)))
			.signWith(secretKey)
			.compact();
	}
}
