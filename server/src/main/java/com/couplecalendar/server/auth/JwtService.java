package com.couplecalendar.server.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

/**
 * 로그인 토큰 (JWT, HS256). 웹·앱 모두 Authorization: Bearer 헤더로 보낸다.
 * 비밀키는 app.jwt-secret (운영은 환경변수 JWT_SECRET, 32자 이상).
 */
@Component
public class JwtService {

	private static final Logger log = LoggerFactory.getLogger(JwtService.class);
	private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder B64D = Base64.getUrlDecoder();
	private static final String HEADER = B64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

	private final ObjectMapper json;
	private final byte[] secret;
	private final Duration ttl;

	public JwtService(ObjectMapper json,
			@Value("${app.jwt-secret}") String secret,
			@Value("${app.jwt-ttl-days:30}") long ttlDays) {
		if (secret.length() < 32) {
			throw new IllegalStateException("app.jwt-secret(JWT_SECRET) 는 32자 이상이어야 해요.");
		}
		if (secret.startsWith("dev-")) {
			log.warn("개발용 JWT 비밀키를 쓰는 중이에요. 운영에서는 JWT_SECRET 을 꼭 설정하세요.");
		}
		this.json = json;
		this.secret = secret.getBytes(StandardCharsets.UTF_8);
		this.ttl = Duration.ofDays(ttlDays);
	}

	/** 로그인 토큰 */
	public String issue(long userId) {
		long now = Instant.now().getEpochSecond();
		return encode(Map.<String, Object>of("sub", String.valueOf(userId), "iat", now, "exp", now + ttl.toSeconds()));
	}

	/**
	 * 짧게 쓰는 일회용 표 (예: 카카오 계정 연결). purpose 가 붙어 있어서 로그인 토큰으로는 못 쓰고,
	 * 로그인 토큰도 이걸로는 못 쓴다.
	 */
	public String issueTicket(long userId, String purpose, Duration ttl) {
		long now = Instant.now().getEpochSecond();
		return encode(Map.<String, Object>of("sub", String.valueOf(userId), "iat", now, "exp", now + ttl.toSeconds(), "purpose", purpose));
	}

	/** 올바르고 만료되지 않은 표면 회원 id, 아니면 null */
	public Long verifyTicket(String token, String purpose) {
		Map<?, ?> claims = claims(token);
		return claims == null || !purpose.equals(claims.get("purpose")) ? null : Long.valueOf((String) claims.get("sub"));
	}

	private String encode(Map<String, Object> claims) {
		String body = HEADER + "." + B64.encodeToString(json.writeValueAsBytes(claims));
		return body + "." + B64.encodeToString(sign(body));
	}

	/** 올바르고 만료되지 않은 로그인 토큰이면 회원 id, 아니면 null */
	public Long verify(String token) {
		Map<?, ?> claims = claims(token);
		return claims == null || claims.containsKey("purpose") ? null : Long.valueOf((String) claims.get("sub"));
	}

	/** 서명·만료를 확인한 내용. 잘못됐으면 null */
	private Map<?, ?> claims(String token) {
		if (token == null) {
			return null;
		}
		String[] parts = token.split("\\.");
		if (parts.length != 3 || !HEADER.equals(parts[0])) {
			return null;
		}
		try {
			byte[] expected = sign(parts[0] + "." + parts[1]);
			if (!MessageDigest.isEqual(expected, B64D.decode(parts[2]))) {
				return null;
			}
			Map<?, ?> claims = json.readValue(B64D.decode(parts[1]), Map.class);
			long exp = ((Number) claims.get("exp")).longValue();
			if (Instant.now().getEpochSecond() >= exp) {
				return null;
			}
			Long.valueOf((String) claims.get("sub")); // 숫자인지 확인
			return claims;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private byte[] sign(String data) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret, "HmacSHA256"));
			return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}
}
