<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { USE_MOCKS } from '@/api/http'
import { enumLabel } from '@/config/labels'
import { navigation } from '@/config/navigation'
import { useSessionStore } from '@/stores/session'
import AppIcon from './AppIcon.vue'

const session = useSessionStore()
const router = useRouter()
const route = useRoute()
const open = ref(false)

const sections = computed(() =>
  navigation
    .map((section) => ({
      ...section,
      items: section.items.filter((item) => session.role !== null && item.roles.includes(session.role)),
    }))
    .filter((section) => section.items.length > 0),
)

watch(
  () => route.fullPath,
  () => (open.value = false),
)

async function signOut() {
  await session.logout()
  await router.replace('/signin')
}
</script>

<template>
  <div class="shell">
    <aside class="sidebar" :class="{ open }">
      <div class="brand">
        <span class="logo"><AppIcon name="pill" :size="18" /></span>
        <div>
          <strong>Supply Chain</strong>
          <span>Command Center</span>
        </div>
      </div>
      <nav aria-label="Main">
        <div v-for="section in sections" :key="section.title" class="section">
          <div class="section-title">{{ section.title }}</div>
          <RouterLink v-for="item in section.items" :key="item.to" :to="item.to" class="nav-link">
            <AppIcon :name="item.icon" />
            <span>{{ item.label }}</span>
          </RouterLink>
        </div>
      </nav>
      <div v-if="session.me" class="account">
        <div class="who">
          <span class="email" :title="session.me.email">{{ session.me.email }}</span>
          <span class="role">{{ enumLabel('role', session.me.role).label }}</span>
        </div>
        <button class="btn btn-ghost btn-icon signout" type="button" title="Sign out" @click="signOut">
          <AppIcon name="logout" />
        </button>
      </div>
    </aside>
    <div v-if="open" class="scrim" @click="open = false" />

    <div class="main">
      <header class="topbar">
        <button class="btn btn-ghost btn-icon" type="button" aria-label="Open menu" @click="open = true">
          <AppIcon name="menu" />
        </button>
        <strong>Supply Chain Command Center</strong>
      </header>
      <div v-if="USE_MOCKS" class="mock-ribbon">Demo mode — data comes from the in-browser mock API, not from Spring Boot.</div>
      <main class="content">
        <slot />
      </main>
    </div>
  </div>
</template>

<style scoped>
.shell {
  display: flex;
  min-height: 100vh;
}
.sidebar {
  position: sticky;
  top: 0;
  display: flex;
  flex-direction: column;
  width: 248px;
  height: 100vh;
  flex-shrink: 0;
  background: var(--sidebar-bg);
  color: var(--sidebar-text);
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 18px 14px;
}
.brand strong {
  display: block;
  color: #fff;
  font-size: 14px;
}
.brand span {
  font-size: 12px;
}
.logo {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #0f766e;
  color: #fff;
}
nav {
  flex: 1;
  overflow-y: auto;
  padding: 4px 10px 12px;
}
.section {
  margin-top: 12px;
}
.section-title {
  padding: 0 10px 4px;
  font-size: 11px;
  font-weight: 650;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  color: #6f828c;
}
.nav-link {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 7px;
  color: var(--sidebar-text);
  font-weight: 500;
}
.nav-link:hover {
  background: var(--sidebar-active);
  color: #fff;
  text-decoration: none;
}
.nav-link.router-link-active {
  background: var(--sidebar-active);
  color: #5eead4;
}
.account {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 10px 12px 18px;
  border-top: 1px solid #1d2f37;
}
.who {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.email {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #fff;
  font-size: 13px;
}
.role {
  font-size: 12px;
}
.signout {
  color: var(--sidebar-text);
}
.signout:hover {
  background: var(--sidebar-active) !important;
  color: #fff;
}
.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.topbar {
  display: none;
}
.mock-ribbon {
  padding: 6px 16px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 12px;
  font-weight: 550;
  text-align: center;
}
.content {
  width: 100%;
  max-width: 1320px;
  margin: 0 auto;
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.scrim {
  display: none;
}

@media (max-width: 900px) {
  .sidebar {
    position: fixed;
    z-index: 40;
    left: 0;
    transform: translateX(-100%);
    transition: transform 0.2s;
  }
  .sidebar.open {
    transform: none;
  }
  .scrim {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 30;
    background: rgb(0 0 0 / 40%);
  }
  .topbar {
    position: sticky;
    top: 0;
    z-index: 20;
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 12px;
    background: var(--surface);
    border-bottom: 1px solid var(--border);
  }
  .content {
    padding: 16px 12px;
  }
}
</style>
