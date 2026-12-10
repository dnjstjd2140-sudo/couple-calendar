import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'

import { api } from '../api'
import { useAuth } from '../auth'
import { LogoIcon } from '../components/Brand'
import type { InvitePreview } from '../types'

/** 초대 링크 (/invite/코드): 어떤 방인지 보여 주고, 로그인했으면 들어가기 */
export default function InvitePage() {
  const { code = '' } = useParams()
  const { user } = useAuth()
  const navigate = useNavigate()
  const [preview, setPreview] = useState<InvitePreview | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api
      .invite(code)
      .then(setPreview)
      .catch((e) => setError(e instanceof Error ? e.message : '초대 링크를 열지 못했어요.'))
  }, [code])

  async function join() {
    setBusy(true)
    try {
      const room = await api.joinInvite(code)
      navigate(`/rooms/${room.id}`, { replace: true })
    } catch (e) {
      setError(e instanceof Error ? e.message : '들어가지 못했어요.')
      setBusy(false)
    }
  }

  if (error) {
    return (
      <div className="center-screen">
        <p>{error}</p>
        <Link className="btn primary" to="/" replace>
          내 달력으로
        </Link>
      </div>
    )
  }
  if (!preview || user === undefined) return <div className="center-screen">불러오는 중…</div>

  const names = preview.memberNicknames
  return (
    <div className="auth-screen">
      <div className="auth-card">
        <div className="auth-hero">
          <span className="logo big">
            <LogoIcon size={34} />
          </span>
          <h1>{preview.roomName}</h1>
          <p>
            {names.length > 0
              ? `${names.slice(0, 3).join(', ')}${names.length > 3 ? ` 외 ${names.length - 3}명` : ''}님이 같이 쓰는 달력이에요.`
              : '같이 쓰는 달력이에요.'}
          </p>
        </div>
        {user ? (
          <button className="btn primary full" onClick={join} disabled={busy}>
            {busy ? '들어가는 중…' : `${user.nickname}(으)로 들어가기`}
          </button>
        ) : (
          <Link className="btn primary full" to={`/login?next=${encodeURIComponent(`/invite/${code}`)}`}>
            로그인하고 들어가기
          </Link>
        )}
      </div>
    </div>
  )
}
