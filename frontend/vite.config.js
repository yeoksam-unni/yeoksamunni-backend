import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    // 개발할 때 /api 요청을 Spring 서버로 넘김 (로그인 쿠키도 그대로 오감)
    proxy: { '/api': 'http://localhost:8080' },
  },
})
