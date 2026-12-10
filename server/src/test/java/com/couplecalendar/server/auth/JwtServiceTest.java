package com.couplecalendar.server.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class JwtServiceTest {

	private final JwtService jwt = new JwtService(JsonMapper.builder().build(), "test-secret-0123456789-0123456789-abc", 30);

	@Test
	void 발급한_토큰은_회원id로_풀린다() {
		assertEquals(42L, jwt.verify(jwt.issue(42)));
	}

	@Test
	void 다른_키로_만든_토큰은_거부() {
		JwtService other = new JwtService(JsonMapper.builder().build(), "other-secret-0123456789-0123456789-ab", 30);
		assertNull(jwt.verify(other.issue(42)));
	}

	@Test
	void 고친_토큰은_거부() {
		String[] p = jwt.issue(42).split("\\.");
		String forged = p[0] + "." + p[1].substring(0, p[1].length() - 2) + "xx." + p[2];
		assertNull(jwt.verify(forged));
		assertNull(jwt.verify("garbage"));
		assertNull(jwt.verify(null));
	}

	@Test
	void 만료된_토큰은_거부() {
		JwtService expired = new JwtService(JsonMapper.builder().build(), "test-secret-0123456789-0123456789-abc", 0);
		assertNull(expired.verify(expired.issue(42)));
	}

	@Test
	void 일회용_표는_로그인_토큰으로_못_쓴다() {
		String ticket = jwt.issueTicket(42, "kakao-link", Duration.ofMinutes(10));
		assertEquals(42L, jwt.verifyTicket(ticket, "kakao-link"));
		assertNull(jwt.verify(ticket));
		assertNull(jwt.verifyTicket(ticket, "other"));
		assertNull(jwt.verifyTicket(jwt.issue(42), "kakao-link"));
	}
}
