<script setup lang="ts">
import type { ApiError } from '@/api/http'
import AppIcon from './AppIcon.vue'

/**
 * Shows a spinner while loading, an error with Retry on failure, the default
 * slot otherwise. Content is never shown next to an error (UC14 A3).
 */
defineProps<{ loading: boolean; error: ApiError | null; hasData?: boolean }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <div v-if="error" class="state card" role="alert">
    <AppIcon name="alert" :size="28" class="state-icon danger" />
    <h2>{{ error.status === 403 ? 'Access denied' : error.status === 404 ? 'Not found' : 'Data unavailable' }}</h2>
    <p class="muted">{{ error.message }}</p>
    <button v-if="error.status !== 403 && error.status !== 404" class="btn" type="button" @click="$emit('retry')">
      <AppIcon name="refresh" :size="16" /> Retry
    </button>
  </div>
  <div v-else-if="loading && !hasData" class="state" aria-busy="true">
    <span class="spinner" />
    <p class="muted">Loading…</p>
  </div>
  <template v-else>
    <slot />
  </template>
</template>

<style scoped>
.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 40px 16px;
  text-align: center;
}
.state p {
  max-width: 460px;
}
.danger {
  color: var(--danger);
}
.spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 3px solid var(--border);
  border-top-color: var(--primary);
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
