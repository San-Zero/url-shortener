import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // The backend's CORS allow-list names this exact origin (APP_CORS_ALLOWED_ORIGINS
    // in .env.example). Without strictPort a busy 5173 moves the page to 5174 and
    // every API call fails with a CORS error instead of the server refusing to start.
    port: 5173,
    strictPort: true,
  },
})
