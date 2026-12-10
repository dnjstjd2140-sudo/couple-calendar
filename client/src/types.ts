export interface User {
  id: number
  nickname: string
  profileImageUrl: string | null
  email: string | null
  kakaoLinked: boolean
}

export interface AuthResponse {
  token: string
  user: User
}

/** 방 멤버. colorIndex = 방 안에서 그 사람 일정 색 (MEMBER_COLORS 번호) */
export interface Member {
  userId: number
  nickname: string
  profileImageUrl: string | null
  colorIndex: number
}

export interface RoomSummary {
  id: number
  name: string
  members: Member[]
  nextEvent: { title: string; startDate: string; startTime: string | null } | null
}

export interface RoomDetail {
  id: number
  name: string
  inviteCode: string
  members: Member[]
}

export interface InvitePreview {
  roomName: string
  memberNicknames: string[]
}

export interface CalEvent {
  id: number
  title: string
  startDate: string // YYYY-MM-DD
  endDate: string
  startTime: string | null // HH:mm(:ss), null = 하루 종일
  endTime: string | null
  location: string | null
  memo: string | null
  /** 누구 일정인지 (회원 id), null = 같이 */
  ownerUserId: number | null
  createdBy: number
}

export type EventInput = Omit<CalEvent, 'id' | 'createdBy'>

/** 카톡 알림 상태. available: 서버에 카카오 설정 있음, linked: 카카오 계정 연결, messageAllowed: 메시지 동의까지 */
export interface KakaoStatus {
  available: boolean
  linked: boolean
  messageAllowed: boolean
}
