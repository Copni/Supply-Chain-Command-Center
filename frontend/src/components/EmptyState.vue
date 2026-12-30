<script setup lang="ts">
import AppIcon from './AppIcon.vue'
import type { IconName } from './icons'

withDefaults(defineProps<{ title: string; message?: string; icon?: IconName }>(), { icon: 'inbox' })
</script>

<template>
  <div class="empty">
    <AppIcon :name="icon" :size="28" class="faint" />
    <h3>{{ title }}</h3>
    <p v-if="message" class="muted">{{ message }}</p>
    <slot />
  </div>
</template>

<style scoped>
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 36px 16px;
  text-align: center;
}
.empty p {
  max-width: 420px;
}
</style>
