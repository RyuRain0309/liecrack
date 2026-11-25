import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 저장소 루트의 assets/(구매 에셋, git 제외)를 개발 서버가 읽게 한다
    fs: { allow: ['..'] },
    // 개발 중 /api 요청은 로컬 백엔드(./gradlew bootRun)로 보낸다. 8080이 사용 중이면 API_TARGET으로 바꾼다.
    proxy: {
      '/api': process.env.API_TARGET ?? 'http://localhost:8080',
    },
  },
})
