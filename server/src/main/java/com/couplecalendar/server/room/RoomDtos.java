package com.couplecalendar.server.room;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class RoomDtos {
	private RoomDtos() {
	}

	public record RoomNameRequest(@NotBlank(message = "방 이름을 적어 주세요.") @Size(max = 30, message = "방 이름은 30자까지예요.") String name) {
	}

	public record MemberResponse(Long userId, String nickname, String profileImageUrl, int colorIndex) {
	}

	public record UpcomingEvent(String title, LocalDate startDate, LocalTime startTime) {
	}

	/** 방 목록 한 줄 */
	public record RoomSummary(Long id, String name, List<MemberResponse> members, UpcomingEvent nextEvent) {
	}

	/** 방 안 */
	public record RoomDetail(Long id, String name, String inviteCode, List<MemberResponse> members) {
	}

	/** 초대 링크를 연 사람에게 보여 줄 방 정보 (로그인 전에도 보인다) */
	/** 이 방 카톡 알림 켬/끔 (나 기준) */
	public record NotifySetting(boolean enabled) {
	}

	public record InvitePreview(String roomName, List<String> memberNicknames) {
	}
}
