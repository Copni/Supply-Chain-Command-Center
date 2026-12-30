<script setup lang="ts">
import { useToastStore } from '@/stores/toast'
import AppIcon from './AppIcon.vue'

const toast = useToastStore()
</script>

<template>
  <div class="toasts" aria-live="polite">
    <div v-for="item in toast.toasts" :key="item.id" class="toast" :class="`toast-${item.kind}`" role="status">
      <AppIcon :name="item.kind === 'success' ? 'check' : item.kind === 'error' ? 'alert' : 'info'" />
      <span>{{ item.message }}</span>
      <button class="btn btn-ghost btn-icon btn-sm" type="button" aria-label="Dismiss" @click="toast.dismiss(item.id)">
        <AppIcon name="close" :size="14" />
      </button>
    </div>
  </div>
</template>

<style scoped>
.toasts {
  position: fixed;
  right: 16px;
  bottom: 16px;
  z-index: 60;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-width: min(420px, calc(100vw - 32px));
}
.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 8px 10px 14px;
  border-radius: var(--radius);
  background: var(--surface);
  border: 1px solid var(--border);
  border-left: 4px solid var(--info);
  box-shadow: var(--shadow-lg);
}
.toast span {
  flex: 1;
}
.toast-success {
  border-left-color: var(--success);
  color: var(--success);
}
.toast-error {
  border-left-color: var(--danger);
  color: var(--danger);
}
.toast-info {
  color: var(--info);
}
.toast span {
  color: var(--text);
}
</style>
