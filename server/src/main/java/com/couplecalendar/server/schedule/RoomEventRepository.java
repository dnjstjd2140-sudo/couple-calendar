package com.couplecalendar.server.schedule;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomEventRepository extends JpaRepository<RoomEvent, Long> {

	/** [from, to] 기간과 겹치는 일정 */
	@Query("""
			select e from RoomEvent e
			where e.roomId = :roomId and e.startDate <= :to and e.endDate >= :from
			order by e.startDate, e.startTime nulls first, e.id
			""")
	List<RoomEvent> findOverlapping(@Param("roomId") Long roomId,
			@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** 오늘 이후로 가장 가까운 일정 (방 목록 미리보기) */
	@Query("""
			select e from RoomEvent e
			where e.roomId = :roomId and e.endDate >= :today
			order by e.startDate, e.startTime nulls first, e.id
			""")
	List<RoomEvent> findUpcoming(@Param("roomId") Long roomId, @Param("today") LocalDate today, Limit limit);

	Optional<RoomEvent> findByIdAndRoomId(Long id, Long roomId);

	@Modifying
	@Query("delete from RoomEvent e where e.roomId = :roomId")
	void deleteByRoomId(@Param("roomId") Long roomId);

	/** 방을 나간 사람의 일정은 "같이"로 바꾼다 (색이 남지 않게) */
	@Modifying
	@Query("update RoomEvent e set e.ownerUserId = null where e.roomId = :roomId and e.ownerUserId = :userId")
	void clearOwner(@Param("roomId") Long roomId, @Param("userId") Long userId);
}
