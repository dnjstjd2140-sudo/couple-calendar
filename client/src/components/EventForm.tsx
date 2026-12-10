import { useRef, useState, type FormEvent } from 'react'

import Modal from './Modal'
import { TOGETHER_COLOR, hm, memberColor } from '../lib'
import type { CalEvent, EventInput, Member } from '../types'

interface Props {
  members: Member[]
  /** 수정이면 기존 일정, 추가면 null */
  event: CalEvent | null
  defaultDate: string
  /** 새 일정의 기본 주인 (나) */
  defaultOwner: number | null
  onClose: () => void
  onSubmit: (input: EventInput) => Promise<void>
}

export default function EventForm({ members, event, defaultDate, defaultOwner, onClose, onSubmit }: Props) {
  const [title, setTitle] = useState(event?.title ?? '')
  const [owner, setOwner] = useState<number | null>(event ? event.ownerUserId : defaultOwner)
  const [startDate, setStartDate] = useState(event?.startDate ?? defaultDate)
  const [endDate, setEndDate] = useState(event?.endDate ?? defaultDate)
  const [allDay, setAllDay] = useState(event ? !event.startTime : true)
  const [startTime, setStartTime] = useState(hm(event?.startTime ?? null) || '12:00')
  const [endTime, setEndTime] = useState(hm(event?.endTime ?? null))
  const [location, setLocation] = useState(event?.location ?? '')
  const [memo, setMemo] = useState(event?.memo ?? '')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [titleError, setTitleError] = useState(false)
  const titleRef = useRef<HTMLInputElement>(null)
  /** 여러 날 일정은 시간 없이 날짜만 (하루 종일 체크도 숨김) */
  const multiDay = startDate !== endDate
  const timed = !multiDay && !allDay

  const owners: { value: number | null; label: string; color: string }[] = [
    ...members.map((m) => ({ value: m.userId, label: m.nickname, color: memberColor(m.colorIndex) })),
    { value: null, label: '같이', color: TOGETHER_COLOR },
  ]

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!title.trim()) {
      setTitleError(true)
      titleRef.current?.focus()
      return
    }
    if (endDate < startDate) return setError('끝나는 날이 시작하는 날보다 빨라요.')
    if (timed && endTime && endTime < startTime)
      return setError('끝나는 시간이 시작 시간보다 빨라요.')
    setSaving(true)
    setError(null)
    try {
      await onSubmit({
        title: title.trim(),
        ownerUserId: owner,
        startDate,
        endDate,
        startTime: timed ? startTime : null,
        endTime: timed && endTime ? endTime : null,
        location: location.trim() || null,
        memo: memo.trim() || null,
      })
    } catch (err) {
      setError(err instanceof Error ? err.message : '저장하지 못했어요.')
      setSaving(false)
    }
  }

  return (
    <Modal
      title={event ? '일정 수정' : '새 일정'}
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onClose}>
            취소
          </button>
          <button type="submit" form="event-form" className="btn primary" disabled={saving}>
            {saving ? '저장 중…' : '저장'}
          </button>
        </>
      }
    >
      <form id="event-form" className="form" onSubmit={submit}>
        <label className="field">
          <span>제목</span>
          <input
            ref={titleRef}
            value={title}
            onChange={(e) => {
              setTitle(e.target.value)
              if (e.target.value.trim()) setTitleError(false)
            }}
            className={titleError ? 'invalid' : undefined}
            aria-invalid={titleError}
            placeholder="예) 저녁 약속"
            maxLength={100}
            autoFocus
          />
          {titleError && <small className="field-error">제목을 입력해 주세요.</small>}
        </label>

        <div className="field">
          <span>누구 일정?</span>
          <div className="segmented wrap">
            {owners.map((o) => (
              <button
                key={o.value ?? 'together'}
                type="button"
                className={owner === o.value ? 'on' : ''}
                style={{ ['--c' as string]: o.color }}
                onClick={() => setOwner(o.value)}
              >
                {o.label}
              </button>
            ))}
          </div>
        </div>

        <div className="row">
          <label className="field">
            <span>시작일</span>
            <input
              type="date"
              value={startDate}
              onChange={(e) => {
                setStartDate(e.target.value)
                if (endDate < e.target.value) setEndDate(e.target.value)
              }}
              required
            />
          </label>
          <label className="field">
            <span>종료일</span>
            <input type="date" value={endDate} min={startDate} onChange={(e) => setEndDate(e.target.value)} required />
          </label>
        </div>

        {!multiDay && (
          <label className="check">
            <input type="checkbox" checked={allDay} onChange={(e) => setAllDay(e.target.checked)} />
            하루 종일
          </label>
        )}

        {timed && (
          <div className="row">
            <label className="field">
              <span>시작 시간</span>
              <input type="time" value={startTime} onChange={(e) => setStartTime(e.target.value)} required />
            </label>
            <label className="field">
              <span>끝 시간 (선택)</span>
              <input type="time" value={endTime} onChange={(e) => setEndTime(e.target.value)} />
            </label>
          </div>
        )}

        <label className="field">
          <span>장소 (선택)</span>
          <input value={location} onChange={(e) => setLocation(e.target.value)} maxLength={100} />
        </label>

        <label className="field">
          <span>메모 (선택)</span>
          <textarea value={memo} onChange={(e) => setMemo(e.target.value)} rows={3} maxLength={2000} />
        </label>

        {error && <p className="form-error">{error}</p>}
      </form>
    </Modal>
  )
}
