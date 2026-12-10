package com.couplecalendar.server.auth;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.couplecalendar.server.common.ConflictException;
import com.couplecalendar.server.kakao.KakaoClient;
import com.couplecalendar.server.user.UserDtos.AuthResponse;
import com.couplecalendar.server.user.UserDtos.LoginRequest;
import com.couplecalendar.server.user.UserDtos.SignupRequest;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private static final Logger log = LoggerFactory.getLogger(AuthController.class);
	private static final String STATE_COOKIE = "kakao_state";
	/** 카카오 계정 연결(카톡 알림 켜기) 중일 때 누구에게 연결할지 담는 쿠키 (서명된 일회용 표) */
	private static final String LINK_COOKIE = "kakao_link";
	static final String LINK_PURPOSE = "kakao-link";
	/** 연결할 때 받을 동의: 이미 동의한 항목은 카카오가 다시 안 묻는다 */
	private static final String LINK_SCOPES = "profile_nickname,profile_image,talk_message";
	private static final SecureRandom RANDOM = new SecureRandom();

	private final AuthService auth;
	private final KakaoClient kakao;
	private final JwtService jwt;

	public AuthController(AuthService auth, KakaoClient kakao, JwtService jwt) {
		this.auth = auth;
		this.kakao = kakao;
		this.jwt = jwt;
	}

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthResponse signup(@Validated @RequestBody SignupRequest req) {
		return auth.signup(req);
	}

	@PostMapping("/login")
	public AuthResponse login(@Validated @RequestBody LoginRequest req) {
		return auth.login(req.email(), req.password());
	}

	/**
	 * 카카오 로그인 시작: 카카오 로그인 페이지로 보낸다 (브라우저 페이지 이동으로 연다).
	 * next: 로그인 뒤 돌아갈 화면 경로 (예: /invite/abc). state 는 쿠키와 비교해서 다른 사이트가 끼어드는 걸 막는다.
	 */
	@GetMapping("/kakao/start")
	public ResponseEntity<Void> kakaoStart(@RequestParam(required = false) String next,
			@RequestParam(required = false) String link) {
		if (!kakao.enabled()) {
			return redirect(kakao.baseUrl() + "/login?kakao=disabled");
		}
		boolean linking = link != null;
		if (linking && jwt.verifyTicket(link, LINK_PURPOSE) == null) {
			return redirect(kakao.baseUrl() + "/auth/kakao#error=state");
		}
		byte[] bytes = new byte[18];
		RANDOM.nextBytes(bytes);
		String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		ResponseCookie cookie = ResponseCookie.from(STATE_COOKIE, nonce)
				.httpOnly(true).path("/api/auth/kakao").maxAge(Duration.ofMinutes(10)).sameSite("Lax").build();
		String state = nonce + "." + safeNext(next);
		if (!linking) {
			return redirect(kakao.authorizeUrl(state), cookie, clearLink());
		}
		ResponseCookie linkCookie = ResponseCookie.from(LINK_COOKIE, link)
				.httpOnly(true).path("/api/auth/kakao").maxAge(Duration.ofMinutes(10)).sameSite("Lax").build();
		return redirect(kakao.authorizeUrl(state, LINK_SCOPES), cookie, linkCookie);
	}

	@GetMapping("/kakao/callback")
	public ResponseEntity<Void> kakaoCallback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state,
			@RequestParam(required = false) String error,
			@CookieValue(name = STATE_COOKIE, required = false) String expectedNonce,
			@CookieValue(name = LINK_COOKIE, required = false) String linkTicket) {
		ResponseCookie clear = ResponseCookie.from(STATE_COOKIE, "").path("/api/auth/kakao").maxAge(0).build();
		String page = kakao.baseUrl() + "/auth/kakao";
		int dot = state == null ? -1 : state.indexOf('.');
		String nonce = dot < 0 ? null : state.substring(0, dot);
		String next = dot < 0 ? "/" : safeNext(state.substring(dot + 1));
		if (error != null || code == null) {
			return redirect(page + "#error=cancel", clear, clearLink());
		}
		if (nonce == null || !nonce.equals(expectedNonce)) {
			return redirect(page + "#error=state", clear, clearLink());
		}
		Long linkUserId = linkTicket == null ? null : jwt.verifyTicket(linkTicket, LINK_PURPOSE);
		if (linkTicket != null && linkUserId == null) {
			return redirect(page + "#error=state", clear, clearLink());
		}
		try {
			AuthResponse res = linkUserId == null ? auth.kakaoLogin(code) : auth.kakaoLink(linkUserId, code);
			return redirect(page + "#token=" + enc(res.token()) + "&next=" + enc(next), clear, clearLink());
		} catch (ConflictException e) {
			return redirect(page + "#error=linked", clear, clearLink());
		} catch (RuntimeException e) {
			log.warn("카카오 로그인 실패: {}", e.getMessage());
			return redirect(page + "#error=fail", clear, clearLink());
		}
	}

	/** 다른 사이트로 튕기지 않게 우리 화면 경로(/로 시작, //로 시작하지 않음)만 허용 */
	static String safeNext(String next) {
		if (next == null || !next.startsWith("/") || next.startsWith("//") || next.contains("\\")) {
			return "/";
		}
		return next;
	}

	private static ResponseCookie clearLink() {
		return ResponseCookie.from(LINK_COOKIE, "").path("/api/auth/kakao").maxAge(0).build();
	}

	private static ResponseEntity<Void> redirect(String url, ResponseCookie... cookies) {
		ResponseEntity.BodyBuilder b = ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url));
		for (ResponseCookie c : cookies) {
			if (c != null) {
				b.header(HttpHeaders.SET_COOKIE, c.toString());
			}
		}
		return b.build();
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}
}
