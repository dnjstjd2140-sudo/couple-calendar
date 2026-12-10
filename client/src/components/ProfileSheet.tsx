import { useState, type FormEvent } from 'react'

import { api } from '../api'
import { useAuth } from '../auth'
import Avatar from './Avatar'
import { KakaoNotifyCard, useKakaoStatus } from './KakaoNotify'
import Modal from './Modal'

/** 내 정보: 이름 바꾸기, 카톡 알림, 로그아웃 */
export default function ProfileSheet({ onClose }: { onClose: () => void }) {
  const { user, setUser, signOut } = useAuth()
  const [nickname, setNickname] = useState(user?.nickname ?? '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const kakaoStatus = useKakaoStatus()

  if (!user) return null

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!nickname.trim()) return setError('이름을 적어 주세요.')
    setBusy(true)
    try {
      setUser(await api.rename(nickname.trim()))
      onClose()
    } catch (err) {
      setError(err instanceof Error ? err.message : '저장하지 못했어요.')
      setBusy(false)
    }
  }

  return (
    <Modal
      title="내 정보"
      onClose={onClose}
      footer={
        <>
          <button
            type="button"
            className="btn ghost danger"
            style={{ marginRight: 'auto' }}
            onClick={() => window.confirm('로그아웃할까요?') && signOut()}
          >
            로그아웃
          </button>
          <button type="submit" form="profile-form" className="btn primary" disabled={busy}>
            저장
          </button>
        </>
      }
    >
      <form id="profile-form" className="form" onSubmit={submit}>
        <div className="profile-head">
          <Avatar nickname={user.nickname} imageUrl={user.profileImageUrl} size={56} />
          <div>
            <strong>{user.nickname}</strong>
            <p className="hint">{user.kakaoLinked ? '카카오로 로그인' : user.email}</p>
          </div>
        </div>
        <KakaoNotifyCard status={kakaoStatus} />
        <label className="field">
          <span>이름 (모든 방에서 보이는 이름)</span>
          <input value={nickname} onChange={(e) => setNickname(e.target.value)} maxLength={20} />
        </label>
        {error && <p className="form-error">{error}</p>}
      </form>
    </Modal>
  )
}
