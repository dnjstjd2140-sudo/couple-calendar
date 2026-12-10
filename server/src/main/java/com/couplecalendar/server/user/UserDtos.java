package com.couplecalendar.server.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class UserDtos {
	private UserDtos() {
	}

	public record SignupRequest(
			@NotBlank(message = "이메일을 적어 주세요.") @Email(message = "이메일 형식이 아니에요.") @Size(max = 200) String email,
			@NotBlank(message = "비밀번호를 적어 주세요.") @Size(min = 8, max = 64, message = "비밀번호는 8자 이상이어야 해요.") String password,
			@NotBlank(message = "이름을 적어 주세요.") @Size(max = 20, message = "이름은 20자까지예요.") String nickname) {
	}

	public record LoginRequest(@NotBlank String email, @NotBlank String password) {
	}

	public record RenameRequest(@NotBlank(message = "이름을 적어 주세요.") @Size(max = 20, message = "이름은 20자까지예요.") String nickname) {
	}

	public record UserResponse(Long id, String nickname, String profileImageUrl, String email, boolean kakaoLinked) {
		public static UserResponse from(User u) {
			return new UserResponse(u.getId(), u.getNickname(), u.getProfileImageUrl(), u.getEmail(), u.getKakaoId() != null);
		}
	}

	public record AuthResponse(String token, UserResponse user) {
	}
}
