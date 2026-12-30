<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { USE_MOCKS, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import FormField from '@/components/FormField.vue'
import { homeFor } from '@/config/navigation'
import { useSessionStore } from '@/stores/session'

const session = useSessionStore()
const router = useRouter()
const route = useRoute()

const email = ref('')
const password = ref('')
const busy = ref(false)
const error = ref<string | null>(null)
const expired = route.query.expired === '1'

/**
 * Fictional demo accounts, shown in development only. The mock server and the
 * local H2 seed (V900) use @scc.example; the shared PostgreSQL database is
 * loaded with db/demo/demo_dataset.sql, which uses @solvana.example.
 */
const showDemo = import.meta.env.DEV || USE_MOCKS
const DEMO_PASSWORD = 'SccDemo-Only42!'
const demoDomain = USE_MOCKS ? 'scc.example' : 'solvana.example'
const demoAccounts = [
  { user: 'admin', role: 'Administrator' },
  { user: 'planner.north', role: 'Regional planner (North)' },
  { user: 'pharmacy.north', role: 'Pharmacist (North)' },
  { user: 'pharmacy.south', role: 'Pharmacist (South)' },
  { user: 'quality', role: 'Quality officer' },
  { user: 'supplier.north', role: 'Supplier' },
  { user: 'carrier.south', role: 'Carrier partner' },
].map((account) => ({ email: `${account.user}@${demoDomain}`, role: account.role }))

function useDemo(account: string) {
  email.value = account
  password.value = DEMO_PASSWORD
}

async function submit() {
  error.value = null
  if (!email.value.trim() || !password.value) {
    error.value = 'Enter your email and password.'
    return
  }
  busy.value = true
  try {
    const me = await session.login(email.value.trim(), password.value)
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/') ? route.query.redirect : null
    await router.replace(redirect ?? homeFor(me.role))
  } catch (caught) {
    error.value = toApiError(caught).message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="panel card">
      <div class="brand">
        <span class="logo"><AppIcon name="pill" :size="22" /></span>
        <div>
          <h1>Supply Chain Command Center</h1>
          <p class="muted">Pharmaceutical distribution network</p>
        </div>
      </div>

      <div v-if="expired && !error" class="banner banner-info"><AppIcon name="info" /><p>Your session has expired. Please sign in again.</p></div>
      <div v-if="error" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ error }}</p></div>

      <form class="stack" novalidate @submit.prevent="submit">
        <FormField label="Email">
          <input v-model="email" class="input" type="email" autocomplete="username" autofocus />
        </FormField>
        <FormField label="Password">
          <input v-model="password" class="input" type="password" autocomplete="current-password" />
        </FormField>
        <button class="btn btn-primary" type="submit" :disabled="busy">{{ busy ? 'Signing in…' : 'Sign in' }}</button>
      </form>

      <details v-if="showDemo" class="demo">
        <summary>Demo accounts (fictional data)</summary>
        <p class="faint">Password: <code>{{ DEMO_PASSWORD }}</code></p>
        <button v-for="account in demoAccounts" :key="account.email" type="button" class="demo-account" @click="useDemo(account.email)">
          <span>{{ account.email }}</span>
          <span class="faint">{{ account.role }}</span>
        </button>
      </details>
    </div>
  </div>
</template>

<style scoped>
.page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px 16px;
  background:
    radial-gradient(circle at 20% 10%, color-mix(in srgb, var(--primary) 14%, transparent), transparent 45%),
    var(--bg);
}
.panel {
  width: 100%;
  max-width: 420px;
  padding: 28px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand h1 {
  font-size: 18px;
}
.logo {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #0f766e;
  color: #fff;
}
.demo summary {
  cursor: pointer;
  color: var(--text-muted);
  font-weight: 550;
}
.demo p {
  margin: 8px 0;
}
.demo-account {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  padding: 7px 8px;
  border: none;
  border-radius: var(--radius-sm);
  background: none;
  color: var(--text);
  font: inherit;
  font-size: 13px;
  text-align: left;
  cursor: pointer;
}
.demo-account:hover {
  background: var(--surface-2);
}
</style>
