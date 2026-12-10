import { useEffect, useMemo, useRef } from 'react'

import { WEEKDAYS, eventColor, eventsOn, hm, monthDays, ymd } from '../lib'
import type { CalEvent, Member } from '../types'

const MAX_CHIPS = 3
/** 날짜 숫자 옆 색 점: 일정 하나에 점 하나 (최대 4개) */
const MAX_DOTS = 4

interface Props {
  year: number
  month: number
  events: CalEvent[]
  members: Member[]
  onPickDay: (day: string) => void
  /** 알림 링크로 들어왔을 때 깜박일 날짜 */
  flashDate?: string | null
}

/** 날짜 칸에는 제목만 짧게. 칸을 누르면 그날 일정이 자세히 열린다. */
export default function MonthGrid({ year, month, events, members, onPickDay, flashDate }: Props) {
  const flashRef = useRef<HTMLButtonElement>(null)
  // 깜박이는 칸이 화면 밖이면(휴대폰) 보이게 스크롤
  useEffect(() => {
    if (flashDate) flashRef.current?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }, [flashDate, year, month])
  const days = useMemo(() => monthDays(year, month), [year, month])
  const today = ymd(new Date())

  return (
    <div className="grid">
      {WEEKDAYS.map((w, i) => (
        <div key={w} className={`weekday ${i === 0 ? 'sun' : i === 6 ? 'sat' : ''}`}>
          {w}
        </div>
      ))}
      {days.map((d) => {
        const key = ymd(d)
        const list = eventsOn(events, key)
        const outside = d.getMonth() !== month
        const dow = d.getDay()
        return (
          <button
            key={key}
            ref={key === flashDate ? flashRef : undefined}
            className={`cell ${outside ? 'outside' : ''} ${key === today ? 'today' : ''} ${key === flashDate ? 'flash' : ''}`}
            onClick={() => onPickDay(key)}
            aria-label={`${d.getMonth() + 1}월 ${d.getDate()}일, 일정 ${list.length}개`}
          >
            <span className="cell-head">
              <span className={`daynum ${dow === 0 ? 'sun' : dow === 6 ? 'sat' : ''}`}>{d.getDate()}</span>
              {list.length > 0 && (
                <span className="dots" aria-hidden="true">
                  {list.slice(0, MAX_DOTS).map((e) => (
                    <span key={e.id} className="dot" style={{ background: eventColor(members, e.ownerUserId) }} />
                  ))}
                </span>
              )}
            </span>
            <span className="chips">
              {list.slice(0, MAX_CHIPS).map((e) => {
                const multi = e.startDate !== e.endDate
                return (
                  <span
                    key={e.id}
                    className={`chip ${multi ? 'multi' : ''}`}
                    style={{ ['--c' as string]: eventColor(members, e.ownerUserId) }}
                  >
                    {e.startTime && !multi && <span className="chip-time">{hm(e.startTime)}</span>}
                    <span className="chip-title">{e.title}</span>
                  </span>
                )
              })}
              {list.length > MAX_CHIPS && <span className="more">+{list.length - MAX_CHIPS}</span>}
            </span>
          </button>
        )
      })}
    </div>
  )
}
