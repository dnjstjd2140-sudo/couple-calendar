package com.couplecalendar.server.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** 방 달력의 일정. ownerUserId = 누구 일정인지 (null 이면 "같이"), createdBy = 만든 사람. */
@Entity
@Table(name = "room_events", indexes = @Index(name = "idx_room_events_room_dates", columnList = "roomId,startDate,endDate"))
public class RoomEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long roomId;

	@Column(nullable = false)
	private Long createdBy;

	private Long ownerUserId;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(nullable = false)
	private LocalDate startDate;

	@Column(nullable = false)
	private LocalDate endDate;

	/** null 이면 하루 종일 */
	private LocalTime startTime;

	private LocalTime endTime;

	@Column(length = 100)
	private String location;

	@Column(length = 2000)
	private String memo;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected RoomEvent() {
	}

	public RoomEvent(Long roomId, Long createdBy) {
		this.roomId = roomId;
		this.createdBy = createdBy;
		this.createdAt = Instant.now();
	}

	public void apply(EventDtos.EventRequest req) {
		LocalDate end = req.endDate() == null ? req.startDate() : req.endDate();
		if (end.isBefore(req.startDate())) {
			throw new IllegalArgumentException("끝나는 날이 시작하는 날보다 빨라요.");
		}
		LocalTime start = req.startTime();
		LocalTime finish = start == null ? null : req.endTime();
		if (finish != null && end.equals(req.startDate()) && finish.isBefore(start)) {
			throw new IllegalArgumentException("끝나는 시간이 시작 시간보다 빨라요.");
		}
		this.title = req.title().strip();
		this.ownerUserId = req.ownerUserId();
		this.startDate = req.startDate();
		this.endDate = end;
		this.startTime = start;
		this.endTime = finish;
		this.location = blankToNull(req.location());
		this.memo = blankToNull(req.memo());
		this.updatedAt = Instant.now();
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}

	public Long getId() { return id; }
	public Long getRoomId() { return roomId; }
	public Long getCreatedBy() { return createdBy; }
	public Long getOwnerUserId() { return ownerUserId; }
	public String getTitle() { return title; }
	public LocalDate getStartDate() { return startDate; }
	public LocalDate getEndDate() { return endDate; }
	public LocalTime getStartTime() { return startTime; }
	public LocalTime getEndTime() { return endTime; }
	public String getLocation() { return location; }
	public String getMemo() { return memo; }
}
