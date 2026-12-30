<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppShell from '@/components/AppShell.vue'
import ToastHost from '@/components/ToastHost.vue'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const session = useSessionStore()
// Nothing is drawn until the first navigation has been resolved by the guard.
const resolved = computed(() => session.ready && route.matched.length > 0)
const bare = computed(() => route.meta.public === true || !session.me)
</script>

<template>
  <template v-if="resolved">
    <RouterView v-if="bare" />
    <AppShell v-else>
      <RouterView v-slot="{ Component, route: current }">
        <component :is="Component" :key="current.path" />
      </RouterView>
    </AppShell>
  </template>
  <ToastHost />
</template>
