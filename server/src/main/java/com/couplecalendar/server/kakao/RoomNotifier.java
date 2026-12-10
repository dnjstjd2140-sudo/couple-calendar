package com.couplecalendar.server.kakao;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.HttpClientErrorException;

import com.couplecalendar.server.room.Room;
import com.couplecalendar.server.room.RoomMember;
import com.couplecalendar.server.room.RoomMemberRepository;
import com.couplecalendar.server.room.RoomRepository;
import com.couplecalendar.server.schedule.RoomEventChanged;
import com.couplecalendar.server.user.User;
import com.couplecalendar.server.user.UserKakaoToken;
import com.couplecalendar.server.user.UserKakaoTokenRepository;
import com.couplecalendar.server.user.UserRepository;

/**
 * 방 일정이 바뀌면 그 방의 다른 멤버들에게 카톡으로 알린다.
 * 받는 사람 각자의 카카오 토큰으로 "나와의 채팅"에 보낸다 (친구 목록 권한·검수 없이 된다).
 * 받는 조건: 카카오 연결 + "카카오톡 메시지 전송" 동의 + 그 방 알림 켬. 바꾼 본인에게는 안 보낸다.
 */
@Component
public class RoomNotifier {

	private static final Logger log = LoggerFactory.getLogger(RoomNotifier.class);
	private static final int MAX_TEXT = 200; // 카카오 텍스트 템플릿 최대 길이

	private final KakaoClient kakao;
	private final RoomRepository rooms;
	private final RoomMemberRepository members;
	private final UserRepository users;
	private final UserKakaoTokenRepository tokens;

	public RoomNotifier(KakaoClient kakao, RoomRepository rooms, RoomMemberRepository members, UserRepository users,
			UserKakaoTokenRepository tokens) {
		this.kakao = kakao;
		this.rooms = rooms;
		this.members = members;
		this.users = users;
		this.tokens = tokens;
	}

	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void on(RoomEventChanged e) {
		if (!kakao.enabled()) {
			return;
		}
		Room room = rooms.findById(e.roomId()).orElse(null);
		if (room == null) {
			return;
		}
		List<Long> receivers = members.findByRoomIdOrderByJoinedAtAscIdAsc(e.roomId()).stream()
				.filter(RoomMember::isNotifyEnabled)
				.map(RoomMember::getUserId)
				.filter(id -> id != e.actorId())
				.toList();
		if (receivers.isEmpty()) {
			return;
		}
		String actorName = users.findById(e.actorId()).map(User::getNickname).orElse(null);
		String text = message(room.getName(), actorName, e);
		String url = link(kakao.linkBaseUrl(), e);
		for (UserKakaoToken token : tokens.findByUserIdIn(receivers)) {
			if (token.canSendMessage()) {
				send(token, text, url);
			}
		}
	}

	/** 알림 링크: 그 방 + 그 날짜(화면이 그 달로 가서 깜박인다). 삭제가 아니면 일정 번호도 붙여 그날 목록에서 강조한다. */
	static String link(String base, RoomEventChanged e) {
		String url = base + "/rooms/" + e.roomId() + "?date=" + e.startDate();
		return e.action() == RoomEventChanged.Action.DELETED ? url : url + "&event=" + e.eventId();
	}

	static String message(String roomName, String actorName, RoomEventChanged e) {
		List<String> lines = new ArrayList<>();
		lines.add("[" + roomName + "]");
		lines.add(actorName == null
				? "일정이 " + e.action().label + "됐어요"
				: actorName + "님이 일정을 " + e.action().label + "했어요");
		lines.add("");
		lines.add("📅 " + e.title());
		lines.add("🕒 " + when(e.startDate(), e.endDate(), e.startTime(), e.endTime()));
		if (e.location() != null && !e.location().isBlank()) {
			lines.add("📍 " + e.location());
		}
		String text = String.join("\n", lines);
		return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT - 1) + "…" : text;
	}

	/** 화면과 같은 규칙: 여러 날이면 날짜 범위만, 하루면 시간 또는 '하루 종일' */
	static String when(LocalDate start, LocalDate end, LocalTime startTime, LocalTime endTime) {
		if (!end.equals(start)) {
			return day(start) + " – " + day(end);
		}
		String time = startTime == null ? "하루 종일"
				: endTime == null ? hm(startTime) : hm(startTime) + " – " + hm(endTime);
		return day(start) + " " + time;
	}

	private static String day(LocalDate d) {
		return d.getMonthValue() + "/" + d.getDayOfMonth()
				+ " (" + d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN) + ")";
	}

	private static String hm(LocalTime t) {
		return String.format("%02d:%02d", t.getHour(), t.getMinute());
	}

	/** 토큰을 (필요하면 갱신해서) 넣고 보낸다. 실패하면 로그만 남긴다. */
	private void send(UserKakaoToken token, String text, String url) {
		try {
			if (token.accessExpiredSoon() && !refresh(token)) {
				return;
			}
			try {
				kakao.sendToMe(token.getAccessToken(), text, url);
			} catch (HttpClientErrorException.Unauthorized expired) {
				if (refresh(token)) {
					kakao.sendToMe(token.getAccessToken(), text, url);
				}
			}
		} catch (RuntimeException ex) {
			log.warn("카톡 알림 실패 (user={}): {}", token.getUserId(), ex.getMessage());
		}
	}

	/** 토큰을 새로 받는다. 연결이 끊긴 경우(연결 끊기·동의 철회·만료) 토큰을 지우고 false. */
	private boolean refresh(UserKakaoToken token) {
		try {
			token.apply(kakao.refresh(token.getRefreshToken()));
			tokens.save(token);
			return true;
		} catch (HttpClientErrorException ex) {
			log.info("카카오 연결 해제됨 (user={}): {}", token.getUserId(), ex.getStatusCode());
			tokens.delete(token);
			return false;
		}
	}
}
