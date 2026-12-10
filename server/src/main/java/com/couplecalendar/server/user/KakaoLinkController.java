package com.couplecalendar.server.user;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.couplecalendar.server.auth.AuthUser;
import com.couplecalendar.server.auth.JwtService;
import com.couplecalendar.server.common.NotFoundException;
import com.couplecalendar.server.kakao.KakaoClient;

/** 카톡 알림 상태 + '카톡 알림 켜기' (카카오 계정 연결 / 메시지 동의 추가) */
@RestController
@RequestMapping("/api/me/kakao")
public class KakaoLinkController {

	/** AuthController.LINK_PURPOSE 와 같아야 한다 */
	private static final String LINK_PURPOSE = "kakao-link";

	private final UserRepository users;
	private final UserKakaoTokenRepository tokens;
	private final JwtService jwt;
	private final KakaoClient kakao;

	public KakaoLinkController(UserRepository users, UserKakaoTokenRepository tokens, JwtService jwt, KakaoClient kakao) {
		this.users = users;
		this.tokens = tokens;
		this.jwt = jwt;
		this.kakao = kakao;
	}

	/** available: 서버에 카카오 키가 있는지. linked: 카카오 계정 연결됨. messageAllowed: 카톡 메시지 동의까지 됨 */
	public record KakaoStatus(boolean available, boolean linked, boolean messageAllowed) {
	}

	public record LinkRequest(String next) {
	}

	public record LinkResponse(String url) {
	}

	@GetMapping
	@Transactional(readOnly = true)
	public KakaoStatus status(AuthUser auth) {
		User user = users.findById(auth.id()).orElseThrow(() -> new NotFoundException("회원을 찾을 수 없어요."));
		boolean allowed = tokens.findByUserId(auth.id()).map(UserKakaoToken::canSendMessage).orElse(false);
		return new KakaoStatus(kakao.enabled(), user.getKakaoId() != null, allowed);
	}

	/** 브라우저가 이동할 주소를 준다 (그 주소가 카카오 동의 화면으로 보낸다). 표는 10분 동안만 쓸 수 있다. */
	@PostMapping("/link")
	public LinkResponse link(AuthUser auth, @RequestBody(required = false) LinkRequest req) {
		String ticket = jwt.issueTicket(auth.id(), LINK_PURPOSE, Duration.ofMinutes(10));
		String next = req == null || req.next() == null ? "/" : req.next();
		return new LinkResponse("/api/auth/kakao/start?next=" + enc(next) + "&link=" + enc(ticket));
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}
}
