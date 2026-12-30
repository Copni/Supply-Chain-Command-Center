import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { setSessionListeners } from '@/api/http'
import App from './App.vue'
import { router } from './router'
import { useSessionStore } from './stores/session'
import './styles/main.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)

// Session expired (401): forget the user and go back to the sign-in page.
setSessionListeners(
  () => {
    const session = useSessionStore(pinia)
    const wasSignedIn = session.me !== null
    session.clear()
    const current = router.currentRoute.value
    if (wasSignedIn && !current.meta.public) {
      void router.replace({ path: '/signin', query: { redirect: current.fullPath, expired: '1' } })
    }
  },
  // 403: the screen shows the error message; nothing else to do globally.
  () => {},
)

app.mount('#app')
