<script setup lang="ts">
defineProps<{ label: string; error?: string | null; hint?: string; required?: boolean }>()
</script>

<template>
  <label class="field">
    <span class="field-label">{{ label }}<span v-if="required" class="req" aria-hidden="true"> *</span></span>
    <slot />
    <span v-if="error" class="field-error" role="alert">{{ error }}</span>
    <span v-else-if="hint" class="field-hint">{{ hint }}</span>
  </label>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.field-label {
  font-size: 13px;
  font-weight: 550;
  color: var(--text-muted);
}
.req {
  color: var(--danger);
}
.field-error {
  font-size: 12px;
  color: var(--danger);
}
.field-hint {
  font-size: 12px;
  color: var(--text-faint);
}
</style>
