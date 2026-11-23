import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 개발 중 /api 요청은 로컬 백엔드(./gradlew bootRun)로 보낸다
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
