package com.couplecalendar.server.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

/** 방 일정이 추가·수정·삭제됐다 (커밋 뒤 카톡 알림에 쓴다). actorId: 바꾼 사람 */
public record RoomEventChanged(
		long roomId,
		long eventId,
		long actorId,
		Action action,
		String title,
		LocalDate startDate,
		LocalDate endDate,
		LocalTime startTime,
		LocalTime endTime,
		String location) {

	public enum Action {
		CREATED("추가"), UPDATED("수정"), DELETED("삭제");

		public final String label;

		Action(String label) {
			this.label = label;
		}
	}

	public static RoomEventChanged of(RoomEvent e, long actorId, Action action) {
		return new RoomEventChanged(e.getRoomId(), e.getId(), actorId, action, e.getTitle(), e.getStartDate(), e.getEndDate(),
				e.getStartTime(), e.getEndTime(), e.getLocation());
	}
}
