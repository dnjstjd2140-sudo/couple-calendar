package com.couplecalendar.server.schedule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 예전 2인 달력에서 옮겨 온 일정 중 주인(예전 B)이 아직 가입 전이라 정해지지 않은 것.
 * deploy/migrate-legacy-calendar.sql 이 채우고, 그 방에 처음 들어오는 다른 사람이 주인이 된다 (RoomService.join).
 */
@Entity
@Table(name = "legacy_pending_owner")
public class LegacyPendingOwner {

	@Id
	private Long roomEventId;

	@Column(nullable = false)
	private Long roomId;

	@Column(nullable = false, length = 10)
	private String legacyOwner;

	protected LegacyPendingOwner() {
	}

	public Long getRoomEventId() { return roomEventId; }
	public Long getRoomId() { return roomId; }
	public String getLegacyOwner() { return legacyOwner; }
}
