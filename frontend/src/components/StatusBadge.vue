<script setup lang="ts">
import { computed } from 'vue'
import { enumLabel, type LabelKind } from '@/config/labels'

const props = defineProps<{ kind: LabelKind; value: string | null | undefined }>()
const item = computed(() => enumLabel(props.kind, props.value))
</script>

<template>
  <span class="badge" :class="`badge-${item.tone}`">{{ item.label }}</span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.badge-success {
  background: var(--success-soft);
  color: var(--success);
}
.badge-warning {
  background: var(--warning-soft);
  color: var(--warning);
}
.badge-danger {
  background: var(--danger-soft);
  color: var(--danger);
}
.badge-info {
  background: var(--info-soft);
  color: var(--info);
}
.badge-accent {
  background: var(--accent-soft);
  color: var(--accent);
}
.badge-neutral {
  background: var(--neutral-soft);
  color: var(--neutral);
}
</style>
