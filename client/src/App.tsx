import { Navigate, Route, Routes } from 'react-router-dom'

import { RequireAuth } from './auth'
import InvitePage from './pages/InvitePage'
import KakaoCallbackPage from './pages/KakaoCallbackPage'
import LoginPage from './pages/LoginPage'
import RoomPage from './pages/RoomPage'
import RoomsPage from './pages/RoomsPage'

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/auth/kakao" element={<KakaoCallbackPage />} />
      <Route path="/invite/:code" element={<InvitePage />} />
      <Route
        path="/"
        element={
          <RequireAuth>
            <RoomsPage />
          </RequireAuth>
        }
      />
      <Route
        path="/rooms/:roomId"
        element={
          <RequireAuth>
            <RoomPage />
          </RequireAuth>
        }
      />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
