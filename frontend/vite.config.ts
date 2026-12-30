import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

// In development the Vite server proxies the Spring Boot endpoints, so the
// browser sees a single origin: the session cookie and CSRF token just work.
// changeOrigin stays false so that Spring builds its redirects (after login,
// logout) on the Vite host instead of jumping to port 8080.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_BACKEND_URL || 'http://localhost:8080'
  const proxied = { target, changeOrigin: false }

  return {
    plugins: [vue()],
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
    },
    server: {
      port: 5173,
      proxy: {
        '/api': proxied,
        '/login': proxied,
        '/logout': proxied,
      },
    },
  }
})
