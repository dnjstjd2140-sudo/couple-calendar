package com.couplecalendar.server.auth;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.couplecalendar.server.common.ConflictException;
import com.couplecalendar.server.common.UnauthorizedException;
import com.couplecalendar.server.kakao.KakaoClient;
import com.couplecalendar.server.user.User;
import com.couplecalendar.server.user.UserDtos.AuthResponse;
import com.couplecalendar.server.user.UserDtos.SignupRequest;
import com.couplecalendar.server.user.UserDtos.UserResponse;
import com.couplecalendar.server.user.UserKakaoToken;
import com.couplecalendar.server.user.UserKakaoTokenRepository;
import com.couplecalendar.server.user.UserRepository;

@Service
public class AuthService {

	/** 카카오에서 닉네임을 못 받았을 때(닉네임 동의 없음) 쓰는 이름 */
	static final String DEFAULT_KAKAO_NICKNAME = "카카오 사용자";

	private final UserRepository users;
	private final UserKakaoTokenRepository kakaoTokens;
	private final PasswordEncoder passwords;
	private final JwtService jwt;
	private final KakaoClient kakao;

	public AuthService(UserRepository users, UserKakaoTokenRepository kakaoTokens, PasswordEncoder passwords,
			JwtService jwt, KakaoClient kakao) {
		this.users = users;
		this.kakaoTokens = kakaoTokens;
		this.passwords = passwords;
		this.jwt = jwt;
		this.kakao = kakao;
	}

	@Transactional
	public AuthResponse signup(SignupRequest req) {
		String email = normalize(req.email());
		if (users.existsByEmail(email)) {
			throw new ConflictException("이미 가입된 이메일이에요. 로그인해 주세요.");
		}
		User user = users.save(User.withEmail(email, passwords.encode(req.password()), req.nickname().strip()));
		return issue(user);
	}

	@Transactional(readOnly = true)
	public AuthResponse login(String email, String password) {
		User user = users.findByEmail(normalize(email))
				.filter(u -> u.getPasswordHash() != null && passwords.matches(password, u.getPasswordHash()))
				.orElseThrow(() -> new UnauthorizedException("이메일 또는 비밀번호가 맞지 않아요."));
		return issue(user);
	}

	/** 카카오 인가 코드 → 토큰 → 회원 찾기(없으면 가입) → 로그인 토큰 */
	@Transactional
	public AuthResponse kakaoLogin(String code) {
		KakaoClient.TokenResponse t = kakao.exchangeCode(code);
		KakaoClient.Me me = kakao.me(t.accessToken());
		String kakaoNickname = kakaoNickname(me);
		User user = users.findByKakaoId(me.id()).orElseGet(() -> users.save(
				User.withKakao(me.id(), kakaoNickname == null ? DEFAULT_KAKAO_NICKNAME : kakaoNickname, me.profileImageUrl())));
		return finishKakao(user, me, t, kakaoNickname);
	}

	/**
	 * 로그인한 회원에 카카오 계정을 연결하거나(이메일 가입자), 동의를 더 받는다(카카오 가입자의 '카톡 알림 켜기').
	 * 그 카카오 계정이 다른 회원에 이미 연결돼 있으면 409.
	 */
	@Transactional
	public AuthResponse kakaoLink(long userId, String code) {
		KakaoClient.TokenResponse t = kakao.exchangeCode(code);
		KakaoClient.Me me = kakao.me(t.accessToken());
		User user = users.findById(userId).orElseThrow(() -> new UnauthorizedException("다시 로그인해 주세요."));
		users.findByKakaoId(me.id()).filter(other -> !other.getId().equals(userId)).ifPresent(other -> {
			throw new ConflictException("이 카카오 계정은 다른 회원에 이미 연결돼 있어요.");
		});
		if (user.getKakaoId() == null) {
			user.linkKakao(me.id());
		} else if (user.getKakaoId() != me.id()) {
			throw new ConflictException("이미 다른 카카오 계정이 연결돼 있어요.");
		}
		return finishKakao(user, me, t, kakaoNickname(me));
	}

	private static String kakaoNickname(KakaoClient.Me me) {
		return me.nickname() == null || me.nickname().isBlank() ? null
				: me.nickname().strip().substring(0, Math.min(20, me.nickname().strip().length()));
	}

	private AuthResponse finishKakao(User user, KakaoClient.Me me, KakaoClient.TokenResponse t, String kakaoNickname) {
		// 처음엔 닉네임 동의가 없어서 기본 이름이 들어갔다면, 이번에 받은 카카오 닉네임으로 채운다 (직접 바꾼 이름은 그대로)
		if (kakaoNickname != null && DEFAULT_KAKAO_NICKNAME.equals(user.getNickname())) {
			user.rename(kakaoNickname);
		}
		user.updateKakaoProfileImage(me.profileImageUrl());
		UserKakaoToken token = kakaoTokens.findByUserId(user.getId()).orElseGet(() -> new UserKakaoToken(user.getId()));
		token.apply(t);
		kakaoTokens.save(token);
		return issue(user);
	}

	private AuthResponse issue(User user) {
		return new AuthResponse(jwt.issue(user.getId()), UserResponse.from(user));
	}

	private static String normalize(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}
}
