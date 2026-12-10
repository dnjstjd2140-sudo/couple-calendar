package com.couplecalendar.server.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SafeNextTest {

	@Test
	void 우리_화면_경로만_허용() {
		assertEquals("/invite/abc", AuthController.safeNext("/invite/abc"));
		assertEquals("/", AuthController.safeNext(null));
		assertEquals("/", AuthController.safeNext("https://evil.com"));
		assertEquals("/", AuthController.safeNext("//evil.com"));
		assertEquals("/", AuthController.safeNext("/\\evil.com"));
	}
}
