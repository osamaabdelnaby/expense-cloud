import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// The SPA talks to the API Gateway (port 7000) directly, so no dev proxy is
// needed — cross-origin calls are permitted by the gateway's global CORS config.
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    strictPort: true,
    open: false
  }
})
