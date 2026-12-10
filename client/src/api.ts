import type { AuthResponse, CalEvent, EventInput, InvitePreview, KakaoStatus, RoomDetail, RoomSummary, User } from './types'

const BASE = import.meta.env.VITE_API_BASE_URL ?? '/api'
const TOKEN_KEY = 'ct:token'

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message)
  }
}

/* ---------- 로그인 토큰 (이 기기에만 저장) ---------- */

export const tokenStore = {
  get(): string | null {
    try {
      return localStorage.getItem(TOKEN_KEY)
    } catch {
      return null
    }
  },
  set(token: string) {
    try {
      localStorage.setItem(TOKEN_KEY, token)
    } catch {
      /* 저장 불가(사생활 보호 모드 등) */
    }
  },
  clear() {
    try {
      localStorage.removeItem(TOKEN_KEY)
    } catch {
      /* 무시 */
    }
  },
}

/** 토큰이 만료·무효가 되면 화면이 로그인으로 돌아가도록 알린다 */
export const UNAUTHORIZED_EVENT = 'ct:unauthorized'

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const token = tokenStore.get()
  const res = await fetch(BASE + path, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init?.headers,
    },
  })
  if (!res.ok) {
    let message = '요청에 실패했어요. 잠시 후 다시 시도해 주세요.'
    try {
      const body = await res.json()
      if (body?.message) message = body.message
    } catch {
      /* 본문 없음 */
    }
    if (res.status === 401 && token) {
      tokenStore.clear()
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
    }
    throw new ApiError(res.status, message)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

const json = (method: string, body?: unknown): RequestInit => ({
  method,
  body: body === undefined ? undefined : JSON.stringify(body),
})

export const api = {
  signup: (email: string, password: string, nickname: string) =>
    request<AuthResponse>('/auth/signup', json('POST', { email, password, nickname })),
  login: (email: string, password: string) => request<AuthResponse>('/auth/login', json('POST', { email, password })),
  /** 카카오 로그인 페이지로 가는 주소 (페이지 이동으로 연다). next: 로그인 뒤 돌아올 화면 */
  kakaoLoginUrl: (next: string) => `${BASE}/auth/kakao/start?next=${encodeURIComponent(next)}`,

  me: () => request<User>('/me'),
  rename: (nickname: string) => request<User>('/me', json('PATCH', { nickname })),
  kakaoStatus: () => request<KakaoStatus>('/me/kakao'),
  /** 카톡 알림 켜기: 받은 주소로 페이지를 옮기면 카카오 동의 화면이 열린다 */
  kakaoLink: (next: string) => request<{ url: string }>('/me/kakao/link', json('POST', { next })),

  rooms: () => request<RoomSummary[]>('/rooms'),
  createRoom: (name: string) => request<RoomDetail>('/rooms', json('POST', { name })),
  room: (id: number) => request<RoomDetail>(`/rooms/${id}`),
  renameRoom: (id: number, name: string) => request<RoomDetail>(`/rooms/${id}`, json('PATCH', { name })),
  resetInvite: (id: number) => request<RoomDetail>(`/rooms/${id}/invite`, json('POST')),
  leaveRoom: (id: number) => request<void>(`/rooms/${id}/members/me`, json('DELETE')),
  roomNotify: (id: number) => request<{ enabled: boolean }>(`/rooms/${id}/members/me/notify`),
  setRoomNotify: (id: number, enabled: boolean) =>
    request<{ enabled: boolean }>(`/rooms/${id}/members/me/notify`, json('PUT', { enabled })),

  invite: (code: string) => request<InvitePreview>(`/invites/${code}`),
  joinInvite: (code: string) => request<RoomDetail>(`/invites/${code}/join`, json('POST')),

  listEvents: (roomId: number, from: string, to: string) =>
    request<CalEvent[]>(`/rooms/${roomId}/events?from=${from}&to=${to}`),
  createEvent: (roomId: number, input: EventInput) =>
    request<CalEvent>(`/rooms/${roomId}/events`, json('POST', input)),
  updateEvent: (roomId: number, id: number, input: EventInput) =>
    request<CalEvent>(`/rooms/${roomId}/events/${id}`, json('PUT', input)),
  deleteEvent: (roomId: number, id: number) => request<void>(`/rooms/${roomId}/events/${id}`, json('DELETE')),
}
