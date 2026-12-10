package com.couplecalendar.server.schedule;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LegacyPendingOwnerRepository extends JpaRepository<LegacyPendingOwner, Long> {

	boolean existsByRoomId(Long roomId);

	/** 주인 없는 예전 일정을 userId 의 일정으로. 그 사이 누가 주인을 정했으면(같이 아님) 그대로 둔다. */
	@Modifying
	@Query("""
			update RoomEvent e set e.ownerUserId = :userId, e.createdBy = :userId
			where e.roomId = :roomId and e.ownerUserId is null
			  and e.id in (select p.roomEventId from LegacyPendingOwner p where p.roomId = :roomId)
			""")
	int assignTo(@Param("roomId") Long roomId, @Param("userId") Long userId);

	@Modifying
	@Query("delete from LegacyPendingOwner p where p.roomId = :roomId")
	void deleteByRoomId(@Param("roomId") Long roomId);
}
