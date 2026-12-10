package com.couplecalendar.server.schedule;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.couplecalendar.server.auth.AuthUser;
import com.couplecalendar.server.common.NotFoundException;
import com.couplecalendar.server.room.Room;
import com.couplecalendar.server.room.RoomService;
import com.couplecalendar.server.schedule.EventDtos.EventRequest;
import com.couplecalendar.server.schedule.EventDtos.EventResponse;
import com.couplecalendar.server.schedule.RoomEventChanged.Action;

@RestController
@RequestMapping("/api/rooms/{roomId}/events")
public class RoomEventController {

	private final RoomService rooms;
	private final RoomEventRepository events;
	private final ApplicationEventPublisher publisher;

	public RoomEventController(RoomService rooms, RoomEventRepository events, ApplicationEventPublisher publisher) {
		this.rooms = rooms;
		this.events = events;
		this.publisher = publisher;
	}

	@GetMapping
	@Transactional(readOnly = true)
	public List<EventResponse> list(AuthUser auth, @PathVariable long roomId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 120) {
			throw new IllegalArgumentException("조회 기간이 올바르지 않아요.");
		}
		rooms.requireMember(auth.id(), roomId);
		return events.findOverlapping(roomId, from, to).stream().map(EventResponse::from).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Transactional
	public EventResponse create(AuthUser auth, @PathVariable long roomId, @Validated @RequestBody EventRequest req) {
		Room room = rooms.requireMember(auth.id(), roomId);
		checkOwner(roomId, req);
		RoomEvent event = new RoomEvent(roomId, auth.id());
		event.apply(req);
		events.save(event);
		room.touch();
		publisher.publishEvent(RoomEventChanged.of(event, auth.id(), Action.CREATED));
		return EventResponse.from(event);
	}

	@PutMapping("/{id}")
	@Transactional
	public EventResponse update(AuthUser auth, @PathVariable long roomId, @PathVariable long id,
			@Validated @RequestBody EventRequest req) {
		Room room = rooms.requireMember(auth.id(), roomId);
		checkOwner(roomId, req);
		RoomEvent event = find(roomId, id);
		event.apply(req);
		room.touch();
		publisher.publishEvent(RoomEventChanged.of(event, auth.id(), Action.UPDATED));
		return EventResponse.from(event);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Transactional
	public void delete(AuthUser auth, @PathVariable long roomId, @PathVariable long id) {
		Room room = rooms.requireMember(auth.id(), roomId);
		RoomEvent event = find(roomId, id);
		events.delete(event);
		room.touch();
		publisher.publishEvent(RoomEventChanged.of(event, auth.id(), Action.DELETED));
	}

	private RoomEvent find(long roomId, long id) {
		return events.findByIdAndRoomId(id, roomId).orElseThrow(() -> new NotFoundException("일정을 찾을 수 없어요."));
	}

	/** "누구 일정"은 이 방의 멤버여야 한다 */
	private void checkOwner(long roomId, EventRequest req) {
		if (req.ownerUserId() != null && !rooms.isMember(roomId, req.ownerUserId())) {
			throw new IllegalArgumentException("이 방에 없는 사람의 일정으로 할 수 없어요.");
		}
	}
}
