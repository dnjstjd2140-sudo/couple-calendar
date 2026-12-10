import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'

import { api, tokenStore } from '../api'
import { useAuth } from '../auth'
import { safeNext } from './LoginPage'

const ERRORS: Record<string, string> = {
  cancel: '카카오 로그인을 취소했어요.',
  state: '로그인 요청이 만료됐어요. 다시 시도해 주세요.',
  fail: '카카오 로그인에 실패했어요. 잠시 후 다시 시도해 주세요.',
  linked: '이 카카오 계정은 다른 회원에 이미 연결돼 있어요. 그 계정으로 로그인하거나 다른 카카오 계정을 써 주세요.',
}

/** 카카오 로그인에서 돌아오는 화면: 서버가 주소 # 뒤에 토큰(또는 에러)을 붙여 보낸다 */
export default function KakaoCallbackPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const done = useRef(false)

  useEffect(() => {
    if (done.current) return
    done.current = true
    const hash = new URLSearchParams(window.location.hash.slice(1))
    // 토큰이 주소창·방문 기록에 남지 않게 바로 지운다
    window.history.replaceState(null, '', window.location.pathname)
    const err = hash.get('error')
    const token = hash.get('token')
    if (err || !token) {
      setError(ERRORS[err ?? 'fail'] ?? ERRORS.fail)
      return
    }
    tokenStore.set(token)
    api
      .me()
      .then((user) => {
        signIn({ token, user })
        navigate(safeNext(hash.get('next')), { replace: true })
      })
      .catch(() => setError(ERRORS.fail))
  }, [navigate, signIn])

  if (!error) return <div className="center-screen">로그인하는 중…</div>
  return (
    <div className="center-screen">
      <p>{error}</p>
      {tokenStore.get() ? (
        <Link className="btn primary" to="/" replace>
          돌아가기
        </Link>
      ) : (
        <Link className="btn primary" to="/login" replace>
          로그인 화면으로
        </Link>
      )}
    </div>
  )
}
