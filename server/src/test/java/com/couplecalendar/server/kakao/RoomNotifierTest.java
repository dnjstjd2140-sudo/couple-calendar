package com.couplecalendar.server.kakao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import com.couplecalendar.server.schedule.RoomEventChanged;
import com.couplecalendar.server.schedule.RoomEventChanged.Action;

class RoomNotifierTest {

	private static RoomEventChanged event(Action action, LocalDate start, LocalDate end, LocalTime st, LocalTime et,
			String location) {
		return new RoomEventChanged(1, 9, 2, action, "저녁 약속", start, end, st, et, location);
	}

	@Test
	void 하루_일정_시간_있음() {
		String text = RoomNotifier.message("여자친구랑", "원성",
				event(Action.CREATED, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 24),
						LocalTime.of(18, 0), LocalTime.of(20, 30), "성수"));
		assertThat(text).isEqualTo("""
				[여자친구랑]
				원성님이 일정을 추가했어요

				📅 저녁 약속
				🕒 12/24 (목) 18:00 – 20:30
				📍 성수""");
	}

	@Test
	void 여러_날_일정은_날짜만() {
		assertThat(RoomNotifier.when(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 16), LocalTime.NOON, null))
				.isEqualTo("12/11 (금) – 12/16 (수)");
	}

	@Test
	void 하루_종일_이름_모름_장소_없음() {
		String text = RoomNotifier.message("가족", null,
				event(Action.DELETED, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 25), null, null, " "));
		assertThat(text).contains("일정이 삭제됐어요").contains("12/25 (금) 하루 종일").doesNotContain("📍");
	}

	@Test
	void 너무_길면_자른다() {
		String text = RoomNotifier.message("방", "원성", new RoomEventChanged(1, 9, 2, Action.UPDATED, "가".repeat(300),
				LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), null, null, null));
		assertThat(text).hasSize(200).endsWith("…");
	}

	@Test
	void 링크에_날짜와_일정번호() {
		LocalDate d = LocalDate.of(2026, 12, 24);
		assertThat(RoomNotifier.link("http://x", event(Action.CREATED, d, d, null, null, null)))
				.isEqualTo("http://x/rooms/1?date=2026-12-24&event=9");
		assertThat(RoomNotifier.link("http://x", event(Action.DELETED, d, d, null, null, null)))
				.isEqualTo("http://x/rooms/1?date=2026-12-24");
	}
}
