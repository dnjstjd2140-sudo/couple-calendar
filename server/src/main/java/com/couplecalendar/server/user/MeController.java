package com.couplecalendar.server.user;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.couplecalendar.server.auth.AuthUser;
import com.couplecalendar.server.common.NotFoundException;
import com.couplecalendar.server.user.UserDtos.RenameRequest;
import com.couplecalendar.server.user.UserDtos.UserResponse;

@RestController
@RequestMapping("/api/me")
public class MeController {

	private final UserRepository users;

	public MeController(UserRepository users) {
		this.users = users;
	}

	@GetMapping
	@Transactional(readOnly = true)
	public UserResponse me(AuthUser auth) {
		return UserResponse.from(find(auth));
	}

	@PatchMapping
	@Transactional
	public UserResponse rename(AuthUser auth, @Validated @RequestBody RenameRequest req) {
		User user = find(auth);
		user.rename(req.nickname().strip());
		return UserResponse.from(user);
	}

	private User find(AuthUser auth) {
		return users.findById(auth.id()).orElseThrow(() -> new NotFoundException("회원을 찾을 수 없어요."));
	}
}
