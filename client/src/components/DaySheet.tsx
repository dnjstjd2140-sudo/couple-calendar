import Modal from './Modal'
import { dayLabel, eventColor, ownerLabel, whenLabel } from '../lib'
import type { CalEvent, Member } from '../types'

interface Props {
  day: string
  members: Member[]
  events: CalEvent[]
  onClose: () => void
  onAdd: () => void
  onEdit: (e: CalEvent) => void
  onDelete: (e: CalEvent) => void
  /** 알림 링크로 들어온 일정: 카드를 잠깐 강조 */
  highlightId?: number | null
}

/** 날짜를 눌렀을 때: 그날 일정을 자세히 */
export default function DaySheet({ day, members, events, onClose, onAdd, onEdit, onDelete, highlightId }: Props) {
  return (
    <Modal
      title={dayLabel(day)}
      onClose={onClose}
      footer={
        <button className="btn primary full" onClick={onAdd}>
          + 일정 추가
        </button>
      }
    >
      {events.length === 0 ? (
        <p className="empty">아직 일정이 없어요.</p>
      ) : (
        <ul className="event-list">
          {events.map((e) => {
            return (
              <li key={e.id} className={`event-card ${e.id === highlightId ? 'flash' : ''}`} style={{ ['--c' as string]: eventColor(members, e.ownerUserId) }}>
                <div className="event-top">
                  <span className="owner-tag">{ownerLabel(members, e.ownerUserId)}</span>
                  <span className="event-time">
                    {whenLabel(e)}
                  </span>
                </div>
                <h3 className="event-title">{e.title}</h3>
                {e.location && <p className="event-loc">📍 {e.location}</p>}
                {e.memo && <p className="event-memo">{e.memo}</p>}
                <div className="event-actions">
                  <button className="btn ghost sm" onClick={() => onEdit(e)}>
                    수정
                  </button>
                  <button className="btn ghost sm danger" onClick={() => onDelete(e)}>
                    삭제
                  </button>
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </Modal>
  )
}
