<script setup lang="ts">
import type { Tone } from '@/config/labels'
import AppIcon from './AppIcon.vue'
import type { IconName } from './icons'

withDefaults(defineProps<{ label: string; value: number | string; icon: IconName; tone?: Tone; hint?: string; to?: string }>(), {
  tone: 'neutral',
})
</script>

<template>
  <component :is="to ? 'RouterLink' : 'div'" :to="to" class="kpi card" :class="{ link: to }">
    <span class="kpi-icon" :class="`tone-${tone}`"><AppIcon :name="icon" :size="20" /></span>
    <div>
      <div class="kpi-value">{{ value }}</div>
      <div class="kpi-label">{{ label }}</div>
      <div v-if="hint" class="faint kpi-hint">{{ hint }}</div>
    </div>
  </component>
</template>

<style scoped>
.kpi {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px;
  color: inherit;
}
.link:hover {
  border-color: var(--border-strong);
  text-decoration: none;
}
.kpi-icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 10px;
}
.kpi-value {
  font-size: 24px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1.1;
}
.kpi-label {
  color: var(--text-muted);
  font-weight: 550;
}
.kpi-hint {
  font-size: 12px;
}
.tone-success {
  background: var(--success-soft);
  color: var(--success);
}
.tone-warning {
  background: var(--warning-soft);
  color: var(--warning);
}
.tone-danger {
  background: var(--danger-soft);
  color: var(--danger);
}
.tone-info {
  background: var(--info-soft);
  color: var(--info);
}
.tone-accent {
  background: var(--accent-soft);
  color: var(--accent);
}
.tone-neutral {
  background: var(--neutral-soft);
  color: var(--neutral);
}
</style>
