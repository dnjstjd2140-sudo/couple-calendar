package com.couplecalendar.server.room;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomMemberRepository extends JpaRepository<RoomMember, Long> {

	List<RoomMember> findByUserId(Long userId);

	List<RoomMember> findByRoomIdOrderByJoinedAtAscIdAsc(Long roomId);

	List<RoomMember> findByRoomIdIn(Collection<Long> roomIds);

	Optional<RoomMember> findByRoomIdAndUserId(Long roomId, Long userId);

	boolean existsByRoomIdAndUserId(Long roomId, Long userId);

	long countByRoomId(Long roomId);
}
