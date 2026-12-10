package com.couplecalendar.server.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.couplecalendar.server.kakao.KakaoClient;

/**
 * 카카오 로그인 때 받은 토큰. 카톡 알림(메시지 보내기)에 쓴다.
 * scope 에 talk_message 가 있어야 메시지를 보낼 수 있다 (카카오 동의 화면에서 "카카오톡 메시지 전송"에 체크).
 */
@Entity
@Table(name = "user_kakao_tokens")
public class UserKakaoToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private Long userId;

	@Column(nullable = false, length = 1000)
	private String accessToken;

	@Column(nullable = false)
	private Instant accessExpiresAt;

	@Column(nullable = false, length = 1000)
	private String refreshToken;

	@Column(nullable = false)
	private Instant refreshExpiresAt;

	@Column(length = 500)
	private String scope;

	protected UserKakaoToken() {
	}

	public UserKakaoToken(Long userId) {
		this.userId = userId;
	}

	/** 토큰 발급·갱신 응답을 반영. 갱신 응답에는 refresh_token 이나 scope 가 없을 수 있다. */
	public void apply(KakaoClient.TokenResponse t) {
		Instant now = Instant.now();
		this.accessToken = t.accessToken();
		this.accessExpiresAt = now.plusSeconds(t.expiresIn() == null ? 6L * 3600 : t.expiresIn());
		if (t.refreshToken() != null) {
			this.refreshToken = t.refreshToken();
			this.refreshExpiresAt = now.plusSeconds(
					t.refreshTokenExpiresIn() == null ? 60L * 24 * 3600 : t.refreshTokenExpiresIn());
		}
		if (t.scope() != null) {
			this.scope = t.scope();
		}
	}

	/** 곧(1분 안에) 만료되면 true: 보내기 전에 갱신한다 */
	public boolean accessExpiredSoon() {
		return accessExpiresAt == null || Instant.now().plusSeconds(60).isAfter(accessExpiresAt);
	}

	public boolean canSendMessage() {
		return scope != null && java.util.Arrays.asList(scope.split(" ")).contains("talk_message");
	}

	public Long getUserId() { return userId; }
	public String getAccessToken() { return accessToken; }
	public Instant getAccessExpiresAt() { return accessExpiresAt; }
	public String getRefreshToken() { return refreshToken; }
	public Instant getRefreshExpiresAt() { return refreshExpiresAt; }
	public String getScope() { return scope; }
}
