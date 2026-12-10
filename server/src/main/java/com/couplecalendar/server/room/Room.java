package com.couplecalendar.server.room;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 방 = 같이 쓰는 달력 하나 (여자친구랑, 가족, 친구들 …). 초대 링크(inviteCode)로 사람을 들인다. */
@Entity
@Table(name = "rooms")
public class Room {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 30)
	private String name;

	@Column(nullable = false, unique = true, length = 32)
	private String inviteCode;

	@Column(nullable = false)
	private Instant createdAt;

	/** 방 목록 정렬용: 방이 만들어졌거나 일정이 바뀐 마지막 시각 */
	@Column(nullable = false)
	private Instant updatedAt;

	protected Room() {
	}

	public Room(String name, String inviteCode) {
		this.name = name;
		this.inviteCode = inviteCode;
		this.createdAt = Instant.now();
		this.updatedAt = this.createdAt;
	}

	public void rename(String name) {
		this.name = name;
	}

	public void resetInviteCode(String inviteCode) {
		this.inviteCode = inviteCode;
	}

	public void touch() {
		this.updatedAt = Instant.now();
	}

	public Long getId() { return id; }
	public String getName() { return name; }
	public String getInviteCode() { return inviteCode; }
	public Instant getUpdatedAt() { return updatedAt; }
}
