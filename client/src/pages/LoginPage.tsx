import { useState, type FormEvent } from 'react'
import { Navigate, useSearchParams } from 'react-router-dom'

import { api } from '../api'
import { useAuth } from '../auth'
import { LogoIcon } from '../components/Brand'

/** 로그인 뒤 돌아갈 화면 (우리 화면 경로만) */
export function safeNext(next: string | null): string {
  return next && next.startsWith('/') && !next.startsWith('//') ? next : '/'
}

export default function LoginPage() {
  const { user, signIn } = useAuth()
  const [params] = useSearchParams()
  const next = safeNext(params.get('next'))
  const [mode, setMode] = useState<'login' | 'signup'>('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [nickname, setNickname] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(
    params.get('kakao') === 'disabled' ? '카카오 로그인이 아직 준비되지 않았어요. 이메일로 가입해 주세요.' : null,
  )

  if (user) return <Navigate to={next} replace />

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      signIn(mode === 'login' ? await api.login(email, password) : await api.signup(email, password, nickname))
    } catch (err) {
      setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요.')
      setBusy(false)
    }
  }

  return (
    <div className="auth-screen">
      <div className="auth-card">
        <div className="auth-hero">
          <span className="logo big">
            <LogoIcon size={34} />
          </span>
          <h1>캘린더 톡</h1>
          <p>연인, 가족, 친구들과 방마다 따로 쓰는 공유 달력</p>
        </div>

        <a className="btn kakao full kakao-login" href={api.kakaoLoginUrl(next)}>
          <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
            <path
              fill="currentColor"
              d="M12 3C6.48 3 2 6.58 2 11c0 2.85 1.86 5.35 4.66 6.76l-.95 3.48c-.08.3.26.54.52.37l4.13-2.74c.54.07 1.08.11 1.64.11 5.52 0 10-3.58 10-8S17.52 3 12 3z"
            />
          </svg>
          카카오로 시작하기
        </a>

        <div className="divider">
          <span>또는 이메일로</span>
        </div>

        <div className="tabs" role="tablist">
          <button
            role="tab"
            aria-selected={mode === 'login'}
            className={mode === 'login' ? 'on' : ''}
            onClick={() => setMode('login')}
          >
            로그인
          </button>
          <button
            role="tab"
            aria-selected={mode === 'signup'}
            className={mode === 'signup' ? 'on' : ''}
            onClick={() => setMode('signup')}
          >
            회원가입
          </button>
        </div>

        <form className="form" onSubmit={submit}>
          <label className="field">
            <span>이메일</span>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              required
            />
          </label>
          <label className="field">
            <span>비밀번호{mode === 'signup' && ' (8자 이상)'}</span>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              minLength={mode === 'signup' ? 8 : undefined}
              required
            />
          </label>
          {mode === 'signup' && (
            <label className="field">
              <span>이름 (방에서 보이는 이름)</span>
              <input value={nickname} onChange={(e) => setNickname(e.target.value)} maxLength={20} required />
            </label>
          )}
          {error && <p className="form-error">{error}</p>}
          <button type="submit" className="btn primary full" disabled={busy}>
            {busy ? '잠시만요…' : mode === 'login' ? '로그인' : '가입하고 시작하기'}
          </button>
        </form>
      </div>
    </div>
  )
}
