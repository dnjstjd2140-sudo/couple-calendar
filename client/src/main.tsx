import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'

import App from './App'
import { AuthProvider } from './auth'
import './index.css'

// 개발용: 카카오가 127.0.0.1 을 웹 도메인으로 안 받아서 카톡 알림 링크는 localhost 로 온다.
// 로그인 정보는 127.0.0.1 쪽에 저장돼 있으니 같은 화면 그대로 127.0.0.1 로 넘긴다.
if (import.meta.env.DEV && window.location.hostname === 'localhost') {
  const url = new URL(window.location.href)
  url.hostname = '127.0.0.1'
  window.location.replace(url.toString())
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <App />
      </AuthProvider>
    </BrowserRouter>
  </StrictMode>,
)
