package com.couplecalendar.server.room;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.couplecalendar.server.common.ForbiddenException;
import com.couplecalendar.server.common.NotFoundException;
import com.couplecalendar.server.room.RoomDtos.InvitePreview;
import com.couplecalendar.server.room.RoomDtos.MemberResponse;
import com.couplecalendar.server.room.RoomDtos.RoomDetail;
import com.couplecalendar.server.room.RoomDtos.RoomSummary;
import com.couplecalendar.server.room.RoomDtos.UpcomingEvent;
import com.couplecalendar.server.schedule.LegacyPendingOwnerRepository;
import com.couplecalendar.server.schedule.RoomEventRepository;
import com.couplecalendar.server.user.User;
import com.couplecalendar.server.user.UserRepository;

@Service
public class RoomService {

	/** 화면 팔레트 색 개수 (client/src/lib.ts MEMBER_COLORS 와 맞춘다) */
	static final int COLORS = 8;
	static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
	private static final SecureRandom RANDOM = new SecureRandom();

	private final RoomRepository rooms;
	private final RoomMemberRepository members;
	private final RoomEventRepository events;
	private final UserRepository users;
	private final LegacyPendingOwnerRepository legacyPending;

	public RoomService(RoomRepository rooms, RoomMemberRepository members, RoomEventRepository events,
			UserRepository users, LegacyPendingOwnerRepository legacyPending) {
		this.rooms = rooms;
		this.members = members;
		this.events = events;
		this.users = users;
		this.legacyPending = legacyPending;
	}

	@Transactional(readOnly = true)
	public List<RoomSummary> myRooms(long userId) {
		List<Long> roomIds = members.findByUserId(userId).stream().map(RoomMember::getRoomId).toList();
		if (roomIds.isEmpty()) {
			return List.of();
		}
		List<RoomMember> all = members.findByRoomIdIn(roomIds);
		Map<Long, User> userById = users.findAllById(all.stream().map(RoomMember::getUserId).collect(Collectors.toSet()))
				.stream().collect(Collectors.toMap(User::getId, Function.identity()));
		Map<Long, List<RoomMember>> byRoom = all.stream().collect(Collectors.groupingBy(RoomMember::getRoomId));
		LocalDate today = LocalDate.now(ZONE);
		return rooms.findAllById(roomIds).stream()
				.sorted(Comparator.comparing(Room::getUpdatedAt).reversed())
				.map(r -> new RoomSummary(r.getId(), r.getName(),
						toMembers(byRoom.getOrDefault(r.getId(), List.of()), userById),
						events.findUpcoming(r.getId(), today, Limit.of(1)).stream()
								.findFirst()
								.map(e -> new UpcomingEvent(e.getTitle(), e.getStartDate(), e.getStartTime()))
								.orElse(null)))
				.toList();
	}

	@Transactional
	public RoomDetail create(long userId, String name) {
		Room room = rooms.save(new Room(name.strip(), newInviteCode()));
		members.save(new RoomMember(room.getId(), userId, 0));
		return detail(room);
	}

	@Transactional(readOnly = true)
	public RoomDetail get(long userId, long roomId) {
		return detail(requireMember(userId, roomId));
	}

	@Transactional
	public RoomDetail rename(long userId, long roomId, String name) {
		Room room = requireMember(userId, roomId);
		room.rename(name.strip());
		return detail(room);
	}

	@Transactional
	public RoomDetail resetInvite(long userId, long roomId) {
		Room room = requireMember(userId, roomId);
		room.resetInviteCode(newInviteCode());
		return detail(room);
	}

	/** 방 나가기. 마지막 사람이 나가면 방과 일정을 지운다. */
	@Transactional
	public void leave(long userId, long roomId) {
		Room room = requireMember(userId, roomId);
		members.findByRoomIdAndUserId(roomId, userId).ifPresent(members::delete);
		members.flush();
		if (members.countByRoomId(roomId) == 0) {
			events.deleteByRoomId(roomId);
			rooms.delete(room);
		} else {
			events.clearOwner(roomId, userId);
		}
	}

	@Transactional(readOnly = true)
	public InvitePreview preview(String inviteCode) {
		Room room = byInvite(inviteCode);
		List<RoomMember> list = members.findByRoomIdOrderByJoinedAtAscIdAsc(room.getId());
		Map<Long, User> userById = users.findAllById(list.stream().map(RoomMember::getUserId).toList())
				.stream().collect(Collectors.toMap(User::getId, Function.identity()));
		return new InvitePreview(room.getName(),
				list.stream().map(m -> userById.get(m.getUserId())).filter(u -> u != null).map(User::getNickname).toList());
	}

	/** 초대 링크로 들어오기. 이미 멤버면 그냥 그 방을 돌려준다. */
	@Transactional
	public RoomDetail join(long userId, String inviteCode) {
		Room room = byInvite(inviteCode);
		if (!members.existsByRoomIdAndUserId(room.getId(), userId)) {
			Set<Integer> used = new HashSet<>();
			members.findByRoomIdOrderByJoinedAtAscIdAsc(room.getId()).forEach(m -> used.add(m.getColorIndex()));
			int color = 0;
			while (used.contains(color) && color < COLORS - 1) {
				color++;
			}
			if (used.contains(color)) {
				color = used.size() % COLORS;
			}
			members.save(new RoomMember(room.getId(), userId, color));
			room.touch();
			// 예전 2인 달력에서 옮겨 온 방이면, 처음 들어오는 사람이 주인이 정해지지 않은 예전 일정(B)을 맡는다
			if (legacyPending.existsByRoomId(room.getId())) {
				legacyPending.assignTo(room.getId(), userId);
				legacyPending.deleteByRoomId(room.getId());
			}
		}
		return detail(room);
	}

	/** 그 방의 멤버인지 확인하고 방을 돌려준다. 다른 서비스(일정)에서도 쓴다. */
	@Transactional(readOnly = true)
	public Room requireMember(long userId, long roomId) {
		Room room = rooms.findById(roomId).orElseThrow(() -> new NotFoundException("방을 찾을 수 없어요."));
		if (!members.existsByRoomIdAndUserId(roomId, userId)) {
			throw new ForbiddenException("이 방의 멤버가 아니에요.");
		}
		return room;
	}

	@Transactional(readOnly = true)
	public boolean notifyEnabled(long userId, long roomId) {
		requireMember(userId, roomId);
		return members.findByRoomIdAndUserId(roomId, userId).map(RoomMember::isNotifyEnabled).orElse(false);
	}

	@Transactional
	public boolean setNotify(long userId, long roomId, boolean enabled) {
		requireMember(userId, roomId);
		RoomMember m = members.findByRoomIdAndUserId(roomId, userId).orElseThrow();
		m.setNotifyEnabled(enabled);
		return enabled;
	}

	public boolean isMember(long roomId, Long userId) {
		return userId != null && members.existsByRoomIdAndUserId(roomId, userId);
	}

	private Room byInvite(String inviteCode) {
		return rooms.findByInviteCode(inviteCode)
				.orElseThrow(() -> new NotFoundException("초대 링크가 만료됐거나 잘못됐어요."));
	}

	private RoomDetail detail(Room room) {
		List<RoomMember> list = members.findByRoomIdOrderByJoinedAtAscIdAsc(room.getId());
		Map<Long, User> userById = users.findAllById(list.stream().map(RoomMember::getUserId).toList())
				.stream().collect(Collectors.toMap(User::getId, Function.identity()));
		return new RoomDetail(room.getId(), room.getName(), room.getInviteCode(), toMembers(list, userById));
	}

	private static List<MemberResponse> toMembers(List<RoomMember> list, Map<Long, User> userById) {
		return list.stream()
				.sorted(Comparator.comparing(RoomMember::getJoinedAt))
				.filter(m -> userById.containsKey(m.getUserId()))
				.map(m -> {
					User u = userById.get(m.getUserId());
					return new MemberResponse(u.getId(), u.getNickname(), u.getProfileImageUrl(), m.getColorIndex());
				})
				.toList();
	}

	private static String newInviteCode() {
		byte[] bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}
}
