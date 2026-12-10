import { useEffect, useState, type FormEvent } from 'react'

import { api } from '../api'
import { useAuth } from '../auth'
import Avatar from './Avatar'
import { KakaoNotifyCard, useKakaoStatus } from './KakaoNotify'
import Modal from './Modal'
import { copyText, inviteUrl } from '../lib'
import type { RoomDetail } from '../types'

interface Props {
  room: RoomDetail
  onClose: () => void
  onChange: (room: RoomDetail) => void
  onLeft: () => void
  onToast: (msg: string) => void
}

/** 방 설정: 이름, 초대 링크, 카톡 알림, 멤버, 나가기 */
export default function RoomSettingsSheet({ room, onClose, onChange, onLeft, onToast }: Props) {
  const { user } = useAuth()
  const [name, setName] = useState(room.name)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const kakaoStatus = useKakaoStatus()
  const [notify, setNotify] = useState<boolean | null>(null)

  useEffect(() => {
    api
      .roomNotify(room.id)
      .then((r) => setNotify(r.enabled))
      .catch(() => setNotify(null))
  }, [room.id])

  async function toggleNotify(enabled: boolean) {
    setNotify(enabled)
    try {
      setNotify((await api.setRoomNotify(room.id, enabled)).enabled)
      onToast(enabled ? '이 방 카톡 알림을 켰어요.' : '이 방 카톡 알림을 껐어요.')
    } catch (err) {
      setNotify(!enabled)
      setError(err instanceof Error ? err.message : '알림 설정을 바꾸지 못했어요.')
    }
  }

  async function save(e: FormEvent) {
    e.preventDefault()
    if (!name.trim()) return setError('방 이름을 적어 주세요.')
    setBusy(true)
    try {
      onChange(await api.renameRoom(room.id, name.trim()))
      onClose()
    } catch (err) {
      setError(err instanceof Error ? err.message : '저장하지 못했어요.')
      setBusy(false)
    }
  }

  async function copyInvite() {
    const ok = await copyText(inviteUrl(room.inviteCode))
    onToast(ok ? '초대 링크를 복사했어요. 카톡으로 보내 주세요!' : '링크를 복사하지 못했어요.')
  }

  async function resetInvite() {
    if (!window.confirm('새 초대 링크를 만들까요? 예전 링크로는 더 이상 들어올 수 없어요.')) return
    try {
      onChange(await api.resetInvite(room.id))
      onToast('새 초대 링크를 만들었어요.')
    } catch (err) {
      setError(err instanceof Error ? err.message : '링크를 바꾸지 못했어요.')
    }
  }

  async function leave() {
    const last = room.members.length <= 1
    const msg = last
      ? `'${room.name}' 방을 나갈까요? 마지막 멤버라서 방과 일정이 모두 지워져요.`
      : `'${room.name}' 방을 나갈까요?`
    if (!window.confirm(msg)) return
    try {
      await api.leaveRoom(room.id)
      onLeft()
    } catch (err) {
      setError(err instanceof Error ? err.message : '나가지 못했어요.')
    }
  }

  return (
    <Modal
      title="방 설정"
      onClose={onClose}
      footer={
        <>
          <button type="button" className="btn ghost danger" style={{ marginRight: 'auto' }} onClick={leave}>
            방 나가기
          </button>
          <button type="submit" form="room-settings" className="btn primary" disabled={busy}>
            저장
          </button>
        </>
      }
    >
      <form id="room-settings" className="form" onSubmit={save}>
        <label className="field">
          <span>방 이름</span>
          <input value={name} onChange={(e) => setName(e.target.value)} maxLength={30} />
        </label>

        <div className="field">
          <span>초대 링크</span>
          <div className="invite-box">
            <code>{inviteUrl(room.inviteCode)}</code>
            <button type="button" className="btn primary sm" onClick={copyInvite}>
              복사
            </button>
          </div>
          <button type="button" className="link-btn" onClick={resetInvite}>
            새 링크 만들기
          </button>
        </div>

        <div className="field">
          <span>카톡 알림</span>
          <label className="check">
            <input
              type="checkbox"
              checked={notify ?? false}
              disabled={notify === null}
              onChange={(e) => toggleNotify(e.target.checked)}
            />
            이 방 일정이 바뀌면 카톡으로 알려 주기
          </label>
          {notify && <KakaoNotifyCard status={kakaoStatus} compact />}
        </div>

        <div className="field">
          <span>멤버 {room.members.length}명</span>
          <ul className="member-list">
            {room.members.map((m) => (
              <li key={m.userId}>
                <Avatar nickname={m.nickname} imageUrl={m.profileImageUrl} colorIndex={m.colorIndex} size={32} />
                <span className="member-name">
                  {m.nickname}
                  {m.userId === user?.id && <span className="me-tag">나</span>}
                </span>
              </li>
            ))}
          </ul>
        </div>

        {error && <p className="form-error">{error}</p>}
      </form>
    </Modal>
  )
}
