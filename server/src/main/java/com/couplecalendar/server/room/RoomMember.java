package com.couplecalendar.server.room;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 누가 어느 방에 있는지. colorIndex 는 방 안에서 그 사람 일정 색 (화면 팔레트 번호). */
@Entity
@Table(name = "room_members", uniqueConstraints = @UniqueConstraint(columnNames = { "roomId", "userId" }))
public class RoomMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long roomId;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private int colorIndex;

	@Column(nullable = false)
	private Instant joinedAt;

	/** 이 방 일정이 바뀌면 카톡으로 알려 줄지 (기본 켬) */
	@Column(nullable = false, columnDefinition = "boolean default true")
	private boolean notifyEnabled = true;

	protected RoomMember() {
	}

	public RoomMember(Long roomId, Long userId, int colorIndex) {
		this.roomId = roomId;
		this.userId = userId;
		this.colorIndex = colorIndex;
		this.joinedAt = Instant.now();
	}

	public Long getRoomId() { return roomId; }
	public Long getUserId() { return userId; }
	public int getColorIndex() { return colorIndex; }
	public Instant getJoinedAt() { return joinedAt; }
	public boolean isNotifyEnabled() { return notifyEnabled; }

	public void setNotifyEnabled(boolean notifyEnabled) {
		this.notifyEnabled = notifyEnabled;
	}
}
