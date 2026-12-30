<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import AppIcon from './AppIcon.vue'

withDefaults(defineProps<{ title: string; width?: string }>(), { width: '520px' })
const emit = defineEmits<{ close: [] }>()

function onKey(event: KeyboardEvent) {
  if (event.key === 'Escape') emit('close')
}
onMounted(() => window.addEventListener('keydown', onKey))
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>

<template>
  <Teleport to="body">
    <div class="overlay" @mousedown.self="emit('close')">
      <div class="dialog card" role="dialog" aria-modal="true" :aria-label="title" :style="{ maxWidth: width }">
        <div class="card-header">
          <h2>{{ title }}</h2>
          <span class="spacer" />
          <button class="btn btn-ghost btn-icon" type="button" aria-label="Close" @click="emit('close')">
            <AppIcon name="close" />
          </button>
        </div>
        <div class="card-body body"><slot /></div>
        <div v-if="$slots.footer" class="footer"><slot name="footer" /></div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.overlay {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: grid;
  place-items: center;
  padding: 16px;
  background: rgb(9 16 20 / 55%);
}
.dialog {
  width: 100%;
  max-height: calc(100vh - 32px);
  display: flex;
  flex-direction: column;
  box-shadow: var(--shadow-lg);
}
.body {
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 16px;
  border-top: 1px solid var(--border);
}
</style>
