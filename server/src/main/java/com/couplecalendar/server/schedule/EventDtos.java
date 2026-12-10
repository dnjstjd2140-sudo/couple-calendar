package com.couplecalendar.server.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class EventDtos {
	private EventDtos() {
	}

	/** ownerUserId: 누구 일정인지 (방 멤버의 회원 id), null 이면 "같이" */
	public record EventRequest(
			@NotBlank(message = "제목을 적어 주세요.") @Size(max = 100) String title,
			@NotNull LocalDate startDate,
			LocalDate endDate,
			LocalTime startTime,
			LocalTime endTime,
			@Size(max = 100) String location,
			@Size(max = 2000) String memo,
			Long ownerUserId) {
	}

	public record EventResponse(
			Long id, String title, LocalDate startDate, LocalDate endDate,
			LocalTime startTime, LocalTime endTime, String location, String memo,
			Long ownerUserId, Long createdBy) {
		public static EventResponse from(RoomEvent e) {
			return new EventResponse(e.getId(), e.getTitle(), e.getStartDate(), e.getEndDate(),
					e.getStartTime(), e.getEndTime(), e.getLocation(), e.getMemo(),
					e.getOwnerUserId(), e.getCreatedBy());
		}
	}
}
