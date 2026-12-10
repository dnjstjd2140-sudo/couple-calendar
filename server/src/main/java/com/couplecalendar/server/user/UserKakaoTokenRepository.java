package com.couplecalendar.server.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserKakaoTokenRepository extends JpaRepository<UserKakaoToken, Long> {

	Optional<UserKakaoToken> findByUserId(Long userId);

	List<UserKakaoToken> findByUserIdIn(Collection<Long> userIds);
}
