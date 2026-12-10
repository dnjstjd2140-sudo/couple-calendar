import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    // 카카오 디벨로퍼스가 localhost 주소를 막아서 127.0.0.1 로도 열리게 한다
    host: '127.0.0.1',
    port: 5174,
    proxy: {
      // 백엔드(Spring Boot, :8081)로 프록시 — 배포 시에는 Nginx가 같은 역할을 함
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
    },
  },
})
