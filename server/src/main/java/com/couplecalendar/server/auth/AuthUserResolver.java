package com.couplecalendar.server.auth;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.couplecalendar.server.common.UnauthorizedException;
import com.couplecalendar.server.user.UserRepository;

/** Authorization: Bearer 토큰 → AuthUser. 탈퇴 등으로 회원이 없으면 401. */
@Component
public class AuthUserResolver implements HandlerMethodArgumentResolver {

	private final JwtService jwt;
	private final UserRepository users;

	public AuthUserResolver(JwtService jwt, UserRepository users) {
		this.jwt = jwt;
		this.users = users;
	}

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.getParameterType() == AuthUser.class;
	}

	@Override
	public AuthUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
			NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
		String header = webRequest.getHeader("Authorization");
		String token = header != null && header.startsWith("Bearer ") ? header.substring(7).strip() : null;
		Long userId = jwt.verify(token);
		if (userId == null || !users.existsById(userId)) {
			throw new UnauthorizedException("로그인이 필요해요.");
		}
		return new AuthUser(userId);
	}
}
