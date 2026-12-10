package com.couplecalendar.server.auth;

/**
 * 로그인한 회원. 컨트롤러 메서드 인자로 받으면 로그인이 필요한 API 가 된다 (토큰이 없거나 틀리면 401).
 */
public record AuthUser(long id) {
}
