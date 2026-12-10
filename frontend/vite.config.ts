import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    // En développement, /api est relayé vers Spring Boot : même origine, pas de CORS.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
