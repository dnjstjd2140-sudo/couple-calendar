import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'

import { api } from '../api'
import { useAuth } from '../auth'
import Avatar from '../components/Avatar'
import Brand from '../components/Brand'
import Modal from '../components/Modal'
import ProfileSheet from '../components/ProfileSheet'
import { hm, relativeDayLabel } from '../lib'
import type { RoomSummary } from '../types'

/** 첫 화면: 카톡 채팅 목록처럼 내 방(달력)들 */
export default function RoomsPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [rooms, setRooms] = useState<RoomSummary[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [creating, setCreating] = useState(false)
  const [profileOpen, setProfileOpen] = useState(false)

  const load = useCallback(async () => {
    try {
      setRooms(await api.rooms())
      setError(null)
    } catch (e) {
      setError(e instanceof Error ? e.message : '방 목록을 불러오지 못했어요.')
    }
  }, [])

  useEffect(() => {
    load()
    const onFocus = () => document.visibilityState === 'visible' && load()
    document.addEventListener('visibilitychange', onFocus)
    return () => document.removeEventListener('visibilitychange', onFocus)
  }, [load])

  if (!user) return null

  return (
    <div className="app narrow">
      <header className="topbar">
        <Brand />
        <div className="top-actions">
          <button className="avatar-btn" onClick={() => setProfileOpen(true)} aria-label="내 정보">
            <Avatar nickname={user.nickname} imageUrl={user.profileImageUrl} size={34} />
          </button>
        </div>
      </header>

      <main className="main">
        <div className="list-head">
          <h1>내 달력</h1>
          <button className="btn primary sm" onClick={() => setCreating(true)}>
            + 새 방
          </button>
        </div>

        {error && <p className="form-error">{error}</p>}
        {rooms === null && !error && <p className="empty">불러오는 중…</p>}
        {rooms?.length === 0 && (
          <div className="empty-rooms">
            <p>아직 방이 없어요.</p>
            <p className="hint">
              '여자친구랑', '가족', '친구들'처럼 방을 만들고
              <br />
              초대 링크를 보내 같이 쓰세요.
            </p>
            <button className="btn primary" onClick={() => setCreating(true)}>
              첫 방 만들기
            </button>
          </div>
        )}

        {rooms && rooms.length > 0 && (
          <ul className="room-list">
            {rooms.map((r) => (
              <li key={r.id}>
                <Link className="room-item" to={`/rooms/${r.id}`}>
                  <span className="room-avatars">
                    {r.members.slice(0, 4).map((m) => (
                      <Avatar
                        key={m.userId}
                        nickname={m.nickname}
                        imageUrl={m.profileImageUrl}
                        colorIndex={m.colorIndex}
                        size={r.members.length > 1 ? 26 : 44}
                      />
                    ))}
                  </span>
                  <span className="room-text">
                    <span className="room-name">
                      {r.name}
                      <span className="room-count">{r.members.length}</span>
                    </span>
                    <span className="room-sub">
                      {r.nextEvent
                        ? `${relativeDayLabel(r.nextEvent.startDate)}${r.nextEvent.startTime ? ' ' + hm(r.nextEvent.startTime) : ''} · ${r.nextEvent.title}`
                        : '다가오는 일정이 없어요'}
                    </span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </main>

      {creating && (
        <CreateRoomSheet
          onClose={() => setCreating(false)}
          onCreated={(id) => navigate(`/rooms/${id}?created=1`)}
        />
      )}
      {profileOpen && <ProfileSheet onClose={() => setProfileOpen(false)} />}
    </div>
  )
}

function CreateRoomSheet({ onClose, onCreated }: { onClose: () => void; onCreated: (id: number) => void }) {
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!name.trim()) return setError('방 이름을 적어 주세요.')
    setBusy(true)
    try {
      const room = await api.createRoom(name.trim())
      onCreated(room.id)
    } catch (err) {
      setError(err instanceof Error ? err.message : '방을 만들지 못했어요.')
      setBusy(false)
    }
  }

  return (
    <Modal
      title="새 방"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onClose}>
            취소
          </button>
          <button type="submit" form="room-form" className="btn primary" disabled={busy}>
            만들기
          </button>
        </>
      }
    >
      <form id="room-form" className="form" onSubmit={submit}>
        <label className="field">
          <span>방 이름</span>
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="예) 여자친구랑, 가족, 대학 친구들"
            maxLength={30}
            autoFocus
          />
        </label>
        <p className="hint">만든 뒤에 초대 링크를 보내면 같이 볼 수 있어요.</p>
        {error && <p className="form-error">{error}</p>}
      </form>
    </Modal>
  )
}
