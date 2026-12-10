import type { CalEvent, Member } from './types'

export const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

const pad = (n: number) => String(n).padStart(2, '0')

/** Date → 'YYYY-MM-DD' (로컬 시간 기준) */
export function ymd(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export function parseYmd(s: string): Date {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function addDays(d: Date, n: number): Date {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + n)
}

/** 달력에 보일 날짜들 (앞뒤 달 포함, 일요일 시작, 주 단위) */
export function monthDays(year: number, month: number): Date[] {
  const first = new Date(year, month, 1)
  const start = addDays(first, -first.getDay())
  const daysInMonth = new Date(year, month + 1, 0).getDate()
  const weeks = Math.ceil((first.getDay() + daysInMonth) / 7)
  return Array.from({ length: weeks * 7 }, (_, i) => addDays(start, i))
}

/** 'HH:mm:ss' → 'HH:mm' */
export const hm = (t: string | null) => (t ? t.slice(0, 5) : '')

export function timeLabel(e: Pick<CalEvent, 'startTime' | 'endTime'>): string {
  if (!e.startTime) return '하루 종일'
  return e.endTime ? `${hm(e.startTime)} – ${hm(e.endTime)}` : hm(e.startTime)
}

export function dayLabel(s: string): string {
  const d = parseYmd(s)
  return `${d.getMonth() + 1}월 ${d.getDate()}일 (${WEEKDAYS[d.getDay()]})`
}

/** 방 목록용: 오늘/내일/12월 20일 (토) */
export function relativeDayLabel(s: string): string {
  const today = ymd(new Date())
  if (s <= today) return '오늘'
  if (s === ymd(addDays(new Date(), 1))) return '내일'
  return dayLabel(s)
}

/** 여러 날 일정: 12/11 (금) – 12/16 (수). 하루 일정이면 null */
export function periodLabel(e: Pick<CalEvent, 'startDate' | 'endDate'>): string | null {
  if (e.startDate === e.endDate) return null
  const f = (s: string) => {
    const d = parseYmd(s)
    return `${d.getMonth() + 1}/${d.getDate()} (${WEEKDAYS[d.getDay()]})`
  }
  return `${f(e.startDate)} – ${f(e.endDate)}`
}

/** 일정 카드의 시간 줄: 여러 날이면 날짜 범위만, 하루면 시간 또는 '하루 종일' */
export function whenLabel(e: CalEvent): string {
  return periodLabel(e) ?? timeLabel(e)
}

/* ---------- 멤버 색 ---------- */

/** 서버 RoomService.COLORS 와 개수를 맞춘다 (index.css 의 --m0 ~ --m7) */
export const MEMBER_COLOR_COUNT = 8
export const TOGETHER_COLOR = 'var(--together)'

export function memberColor(colorIndex: number): string {
  return `var(--m${((colorIndex % MEMBER_COLOR_COUNT) + MEMBER_COLOR_COUNT) % MEMBER_COLOR_COUNT})`
}

/** 일정 색: 주인 멤버 색, "같이"(또는 방을 나간 사람)면 같이 색 */
export function eventColor(members: Member[], ownerUserId: number | null): string {
  const m = ownerUserId == null ? undefined : members.find((x) => x.userId === ownerUserId)
  return m ? memberColor(m.colorIndex) : TOGETHER_COLOR
}

export function ownerLabel(members: Member[], ownerUserId: number | null): string {
  if (ownerUserId == null) return '같이'
  return members.find((x) => x.userId === ownerUserId)?.nickname ?? '나간 멤버'
}

/** 하루 종일·여러 날 일정 먼저, 그다음 시간순 */
export function sortEvents(list: CalEvent[]): CalEvent[] {
  return [...list].sort((x, y) => {
    const xs = x.startTime ?? ''
    const ys = y.startTime ?? ''
    if (xs !== ys) return xs < ys ? -1 : 1
    return x.id - y.id
  })
}

export function eventsOn(events: CalEvent[], day: string): CalEvent[] {
  return sortEvents(events.filter((e) => e.startDate <= day && day <= e.endDate))
}

/** http(IP 주소)에서는 navigator.clipboard 가 막혀 있어서 예전 방식으로 대체 */
export async function copyText(text: string): Promise<boolean> {
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text)
      return true
    }
  } catch {
    /* 아래 방식으로 재시도 */
  }
  const ta = document.createElement('textarea')
  ta.value = text
  ta.style.position = 'fixed'
  ta.style.opacity = '0'
  document.body.appendChild(ta)
  ta.select()
  let ok = false
  try {
    ok = document.execCommand('copy')
  } catch {
    ok = false
  }
  document.body.removeChild(ta)
  return ok
}

export function inviteUrl(code: string): string {
  return `${window.location.origin}/invite/${code}`
}
