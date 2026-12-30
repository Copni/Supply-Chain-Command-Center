<script setup lang="ts">
import AppIcon from './AppIcon.vue'

defineProps<{ title: string; subtitle?: string; back?: string }>()
</script>

<template>
  <header class="page-header">
    <div class="titles">
      <RouterLink v-if="back" :to="back" class="back"><AppIcon name="arrowLeft" :size="16" /> Back</RouterLink>
      <h1>{{ title }}</h1>
      <p v-if="subtitle || $slots.subtitle" class="muted">
        <slot name="subtitle">{{ subtitle }}</slot>
      </p>
    </div>
    <div v-if="$slots.actions" class="actions"><slot name="actions" /></div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.titles {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--text-muted);
  font-size: 13px;
}
.actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
