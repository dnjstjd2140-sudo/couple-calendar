package com.couplecalendar.server.room;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.couplecalendar.server.auth.AuthUser;
import com.couplecalendar.server.room.RoomDtos.InvitePreview;
import com.couplecalendar.server.room.RoomDtos.NotifySetting;
import com.couplecalendar.server.room.RoomDtos.RoomDetail;
import com.couplecalendar.server.room.RoomDtos.RoomNameRequest;
import com.couplecalendar.server.room.RoomDtos.RoomSummary;

@RestController
public class RoomController {

	private final RoomService rooms;

	public RoomController(RoomService rooms) {
		this.rooms = rooms;
	}

	@GetMapping("/api/rooms")
	public List<RoomSummary> list(AuthUser auth) {
		return rooms.myRooms(auth.id());
	}

	@PostMapping("/api/rooms")
	@ResponseStatus(HttpStatus.CREATED)
	public RoomDetail create(AuthUser auth, @Validated @RequestBody RoomNameRequest req) {
		return rooms.create(auth.id(), req.name());
	}

	@GetMapping("/api/rooms/{roomId}")
	public RoomDetail get(AuthUser auth, @PathVariable long roomId) {
		return rooms.get(auth.id(), roomId);
	}

	@PatchMapping("/api/rooms/{roomId}")
	public RoomDetail rename(AuthUser auth, @PathVariable long roomId, @Validated @RequestBody RoomNameRequest req) {
		return rooms.rename(auth.id(), roomId, req.name());
	}

	/** 초대 링크 새로 만들기 (예전 링크는 더 이상 안 된다) */
	@PostMapping("/api/rooms/{roomId}/invite")
	public RoomDetail resetInvite(AuthUser auth, @PathVariable long roomId) {
		return rooms.resetInvite(auth.id(), roomId);
	}

	@GetMapping("/api/rooms/{roomId}/members/me/notify")
	public NotifySetting notify(AuthUser auth, @PathVariable long roomId) {
		return new NotifySetting(rooms.notifyEnabled(auth.id(), roomId));
	}

	@PutMapping("/api/rooms/{roomId}/members/me/notify")
	public NotifySetting setNotify(AuthUser auth, @PathVariable long roomId, @RequestBody NotifySetting req) {
		return new NotifySetting(rooms.setNotify(auth.id(), roomId, req.enabled()));
	}

	@DeleteMapping("/api/rooms/{roomId}/members/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void leave(AuthUser auth, @PathVariable long roomId) {
		rooms.leave(auth.id(), roomId);
	}

	/** 초대 링크 미리보기: 로그인 전에도 어떤 방인지 보여 준다 */
	@GetMapping("/api/invites/{code}")
	public InvitePreview preview(@PathVariable String code) {
		return rooms.preview(code);
	}

	@PostMapping("/api/invites/{code}/join")
	public RoomDetail join(AuthUser auth, @PathVariable String code) {
		return rooms.join(auth.id(), code);
	}
}
