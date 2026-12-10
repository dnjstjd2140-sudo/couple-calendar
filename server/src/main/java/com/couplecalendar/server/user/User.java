package com.couplecalendar.server.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 회원. 이메일 가입(email+passwordHash) 이나 카카오 로그인(kakaoId) 중 하나 이상으로 로그인한다. */
@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 20)
	private String nickname;

	@Column(length = 500)
	private String profileImageUrl;

	@Column(unique = true, length = 200)
	private String email;

	@Column(length = 100)
	private String passwordHash;

	@Column(unique = true)
	private Long kakaoId;

	@Column(nullable = false)
	private Instant createdAt;

	protected User() {
	}

	public static User withEmail(String email, String passwordHash, String nickname) {
		User u = new User();
		u.email = email;
		u.passwordHash = passwordHash;
		u.nickname = nickname;
		u.createdAt = Instant.now();
		return u;
	}

	public static User withKakao(long kakaoId, String nickname, String profileImageUrl) {
		User u = new User();
		u.kakaoId = kakaoId;
		u.nickname = nickname;
		u.profileImageUrl = profileImageUrl;
		u.createdAt = Instant.now();
		return u;
	}

	/** 이메일로 가입한 사람이 카카오 계정을 연결 (카톡 알림용) */
	public void linkKakao(long kakaoId) {
		this.kakaoId = kakaoId;
	}

	public void rename(String nickname) {
		this.nickname = nickname;
	}

	/** 카카오 프로필 사진이 바뀌었으면 따라간다 (닉네임은 사용자가 앱에서 바꿀 수 있으니 건드리지 않는다) */
	public void updateKakaoProfileImage(String url) {
		if (url != null && !url.isBlank()) {
			this.profileImageUrl = url;
		}
	}

	public Long getId() { return id; }
	public String getNickname() { return nickname; }
	public String getProfileImageUrl() { return profileImageUrl; }
	public String getEmail() { return email; }
	public String getPasswordHash() { return passwordHash; }
	public Long getKakaoId() { return kakaoId; }
}
