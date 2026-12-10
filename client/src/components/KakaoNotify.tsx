import { useEffect, useState } from 'react'

import { api } from '../api'
import type { KakaoStatus } from '../types'

/** 카톡 알림 상태를 불러온다. 바뀌면 다시 불러오도록 reload 도 준다. */
export function useKakaoStatus() {
  const [status, setStatus] = useState<KakaoStatus | null>(null)
  useEffect(() => {
    let alive = true
    api
      .kakaoStatus()
      .then((s) => alive && setStatus(s))
      .catch(() => alive && setStatus(null))
    return () => {
      alive = false
    }
  }, [])
  return status
}

/** '카톡 알림 켜기': 카카오 동의 화면으로 갔다가 지금 화면으로 돌아온다 */
export async function startKakaoLink() {
  const next = window.location.pathname + window.location.search
  const { url } = await api.kakaoLink(next)
  window.location.assign(url)
}

/**
 * 카톡 알림 안내 카드. 메시지 동의까지 되어 있으면 '켜짐', 아니면 '카톡 알림 켜기' 버튼.
 * compact: 방 설정처럼 좁은 곳에서는 안 켜졌을 때만 보여 준다.
 */
export function KakaoNotifyCard({ status, compact = false }: { status: KakaoStatus | null; compact?: boolean }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  if (!status || !status.available) return null
  if (status.messageAllowed) {
    if (compact) return null
    return (
      <div className="notify-card on">
        <span className="notify-icon" aria-hidden="true">💬</span>
        <div>
          <strong>카톡 알림 켜짐</strong>
          <p className="hint">방 사람이 일정을 바꾸면 카톡 '나와의 채팅'으로 알려 드려요.</p>
        </div>
      </div>
    )
  }

  async function turnOn() {
    setBusy(true)
    setError(null)
    try {
      await startKakaoLink()
    } catch (err) {
      setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요.')
      setBusy(false)
    }
  }

  return (
    <div className="notify-card">
      <span className="notify-icon" aria-hidden="true">💬</span>
      <div className="notify-body">
        <strong>카톡 알림이 꺼져 있어요</strong>
        <p className="hint">
          {status.linked
            ? '카카오톡 메시지 전송에 동의하면 일정이 바뀔 때 카톡으로 알려 드려요.'
            : '카카오 계정을 연결하면 일정이 바뀔 때 카톡으로 알려 드려요.'}
        </p>
        {error && <p className="form-error">{error}</p>}
      </div>
      <button type="button" className="btn kakao sm" onClick={turnOn} disabled={busy}>
        카톡 알림 켜기
      </button>
    </div>
  )
}
