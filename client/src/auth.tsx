import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router-dom'

import { UNAUTHORIZED_EVENT, api, tokenStore } from './api'
import type { AuthResponse, User } from './types'

interface AuthState {
  /** undefined = 확인 중, null = 로그인 안 됨 */
  user: User | null | undefined
  signIn: (res: AuthResponse) => void
  signOut: () => void
  setUser: (u: User) => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null | undefined>(() => (tokenStore.get() ? undefined : null))

  // 저장된 토큰이 아직 유효한지 확인
  useEffect(() => {
    if (!tokenStore.get()) return
    api
      .me()
      .then(setUser)
      .catch(() => setUser(null))
  }, [])

  useEffect(() => {
    const onUnauthorized = () => setUser(null)
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
  }, [])

  const signIn = useCallback((res: AuthResponse) => {
    tokenStore.set(res.token)
    setUser(res.user)
  }, [])

  const signOut = useCallback(() => {
    tokenStore.clear()
    setUser(null)
  }, [])

  const value = useMemo(() => ({ user, signIn, signOut, setUser }), [user, signIn, signOut])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('AuthProvider 밖에서 useAuth 를 썼어요.')
  return ctx
}

/** 로그인해야 볼 수 있는 화면. 로그인 안 됐으면 로그인 화면으로 보내고, 로그인 뒤 다시 이 화면으로 돌아온다. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { user } = useAuth()
  const location = useLocation()
  if (user === undefined) return <div className="center-screen">불러오는 중…</div>
  if (user === null) {
    const next = location.pathname + location.search
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }
  return <>{children}</>
}
