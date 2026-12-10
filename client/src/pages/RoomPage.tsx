import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'

import { ApiError, api } from '../api'
import { useAuth } from '../auth'
import DaySheet from '../components/DaySheet'
import EventForm from '../components/EventForm'
import MonthGrid from '../components/MonthGrid'
import RoomSettingsSheet from '../components/RoomSettingsSheet'
import { TOGETHER_COLOR, copyText, eventsOn, inviteUrl, memberColor, monthDays, ymd } from '../lib'
import type { CalEvent, EventInput, RoomDetail } from '../types'

const REFRESH_MS = 30_000
/** 알림 링크로 들어왔을 때 날짜 칸을 강조하는 시간 (깜박임 3번 약 2.5초 + 옅은 강조 후 사라짐) */
const FLASH_MS = 7_500

type FormState = { event: CalEvent | null; date: string } | null

/** 방 안: 그 방 사람들과 같이 쓰는 월 달력 */
export default function RoomPage() {
  const roomId = Number(useParams().roomId)
  const { user } = useAuth()
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()

  const [room, setRoom] = useState<RoomDetail | null>(null)
  // 카톡 알림 링크(?date=2026-12-24&event=57)로 들어오면: 그 달로 가서 날짜 칸을 깜박이고, 그날 목록에서 그 일정을 강조
  const [flashDate, setFlashDate] = useState<string | null>(null)
  const [highlightId, setHighlightId] = useState<number | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const nowForMonth = new Date()
  const [cursor, setCursor] = useState(() => {
    const now = new Date()
    return { year: now.getFullYear(), month: now.getMonth() }
  })
  const [events, setEvents] = useState<CalEvent[]>([])
  const [selectedDay, setSelectedDay] = useState<string | null>(null)
  const [form, setForm] = useState<FormState>(null)
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [toast, setToast] = useState<string | null>(null)

  const range = useMemo(() => {
    const days = monthDays(cursor.year, cursor.month)
    return { from: ymd(days[0]), to: ymd(days[days.length - 1]) }
  }, [cursor])

  const loadRoom = useCallback(async () => {
    try {
      setRoom(await api.room(roomId))
    } catch (e) {
      if (e instanceof ApiError && (e.status === 403 || e.status === 404)) setLoadError(e.message)
    }
  }, [roomId])

  // 일정 (+ 30초마다, 창으로 돌아올 때 새로고침해서 다른 사람 변경 반영)
  // 달을 빨리 넘기면 예전 달 응답이 늦게 와서 덮어쓸 수 있다 → 마지막 요청 응답만 반영
  const latestLoad = useRef(0)
  const loadEvents = useCallback(async () => {
    const seq = ++latestLoad.current
    try {
      const list = await api.listEvents(roomId, range.from, range.to)
      if (seq === latestLoad.current) setEvents(list)
    } catch {
      /* 다음 새로고침 때 다시 시도 */
    }
  }, [roomId, range])

  useEffect(() => {
    loadRoom()
  }, [loadRoom])

  useEffect(() => {
    loadEvents()
    const timer = window.setInterval(loadEvents, REFRESH_MS)
    const onFocus = () => {
      if (document.visibilityState !== 'visible') return
      loadEvents()
      loadRoom() // 새로 들어온 멤버 반영
    }
    document.addEventListener('visibilitychange', onFocus)
    window.addEventListener('focus', onFocus)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onFocus)
      window.removeEventListener('focus', onFocus)
    }
  }, [loadEvents, loadRoom])

  useEffect(() => {
    const date = params.get('date')
    if (!date || !/^\d{4}-\d{2}-\d{2}$/.test(date)) return
    const [y, m] = date.split('-').map(Number)
    setCursor({ year: y, month: m - 1 })
    setFlashDate(date)
    setHighlightId(Number(params.get('event')) || null)
    // 새로고침·뒤로 가기 때 또 깜박이지 않게 주소에서 뺀다
    setParams({}, { replace: true })
  }, [params, setParams])

  useEffect(() => {
    if (!flashDate) return
    const t = window.setTimeout(() => setFlashDate(null), FLASH_MS)
    return () => window.clearTimeout(t)
  }, [flashDate])

  const pickDay = (day: string) => {
    setSelectedDay(day)
    setFlashDate(null)
  }

  // 방을 막 만들었으면 초대 안내
  useEffect(() => {
    if (params.get('created') && room) {
      setToast('방을 만들었어요! ⚙ 에서 초대 링크를 보내 보세요.')
      setParams({}, { replace: true })
    }
  }, [params, room, setParams])

  useEffect(() => {
    if (!toast) return
    const t = window.setTimeout(() => setToast(null), 2500)
    return () => window.clearTimeout(t)
  }, [toast])

  const moveMonth = (delta: number) =>
    setCursor(({ year, month }) => {
      const d = new Date(year, month + delta, 1)
      return { year: d.getFullYear(), month: d.getMonth() }
    })

  const goToday = () => {
    const now = new Date()
    setCursor({ year: now.getFullYear(), month: now.getMonth() })
  }

  async function shareInvite() {
    if (!room) return
    const ok = await copyText(inviteUrl(room.inviteCode))
    setToast(ok ? '초대 링크를 복사했어요. 카톡으로 보내 주세요!' : '⚙ 설정에서 초대 링크를 복사해 주세요.')
  }

  async function saveEvent(input: EventInput) {
    if (!form) return
    if (form.event) await api.updateEvent(roomId, form.event.id, input)
    else await api.createEvent(roomId, input)
    setForm(null)
    setSelectedDay(input.startDate)
    await loadEvents()
  }

  async function deleteEvent(e: CalEvent) {
    if (!window.confirm(`'${e.title}' 일정을 삭제할까요?`)) return
    try {
      await api.deleteEvent(roomId, e.id)
      await loadEvents()
    } catch (err) {
      setToast(err instanceof Error ? err.message : '삭제하지 못했어요.')
    }
  }

  if (loadError) {
    return (
      <div className="center-screen">
        <p>{loadError}</p>
        <Link className="btn primary" to="/" replace>
          내 달력으로
        </Link>
      </div>
    )
  }

  const members = room?.members ?? []

  const isThisMonth = cursor.year === nowForMonth.getFullYear() && cursor.month === nowForMonth.getMonth()

  return (
    <div className="app">
      <header className="topbar with-line">
        <div className="room-title">
          <Link className="back-btn" to="/">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M15 18l-6-6 6-6" />
            </svg>
            내 달력
          </Link>
          <h1>{room?.name ?? ''}</h1>
          {room && <span className="room-count">{members.length}명</span>}
        </div>
        <div className="top-actions">
          <button className="btn ghost sm" onClick={shareInvite} disabled={!room}>
            초대
          </button>
          <button className="icon-btn" onClick={() => setSettingsOpen(true)} aria-label="방 설정" disabled={!room}>
            ⚙
          </button>
        </div>
      </header>

      <main className="main">
        <div className="month-bar">
          <button className="nav-btn" onClick={() => moveMonth(-1)} aria-label="이전 달">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M15 18l-6-6 6-6" />
            </svg>
          </button>
          <h2 className="month-title">
            {cursor.year}년 {cursor.month + 1}월
          </h2>
          <button className="nav-btn" onClick={() => moveMonth(1)} aria-label="다음 달">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M9 18l6-6-6-6" />
            </svg>
          </button>
          {!isThisMonth && (
            <button className="btn ghost sm today-btn" onClick={goToday}>
              오늘
            </button>
          )}
        </div>

        {room && (
          <div className="legend">
            {members.map((m) => (
              <span key={m.userId}>
                <i style={{ background: memberColor(m.colorIndex) }} />
                {m.nickname}
                {m.userId === user?.id && ' (나)'}
              </span>
            ))}
            <span>
              <i style={{ background: TOGETHER_COLOR }} />
              같이
            </span>
          </div>
        )}

        <MonthGrid
          year={cursor.year}
          month={cursor.month}
          events={events}
          members={members}
          onPickDay={pickDay}
          flashDate={flashDate}
        />
      </main>

      {room && selectedDay && !form && (
        <DaySheet
          day={selectedDay}
          members={members}
          events={eventsOn(events, selectedDay)}
          onClose={() => {
            setSelectedDay(null)
            setHighlightId(null)
          }}
          highlightId={highlightId}
          onAdd={() => setForm({ event: null, date: selectedDay })}
          onEdit={(e) => setForm({ event: e, date: selectedDay })}
          onDelete={deleteEvent}
        />
      )}

      {room && form && (
        <EventForm
          members={members}
          event={form.event}
          defaultDate={form.date}
          defaultOwner={user?.id ?? null}
          onClose={() => setForm(null)}
          onSubmit={saveEvent}
        />
      )}

      {room && settingsOpen && (
        <RoomSettingsSheet
          room={room}
          onClose={() => setSettingsOpen(false)}
          onChange={setRoom}
          onLeft={() => navigate('/', { replace: true })}
          onToast={setToast}
        />
      )}

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}
