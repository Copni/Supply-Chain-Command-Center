<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div class="card">
    <EmptyState title="Access denied" message="Your role does not give access to this screen. Contact an administrator if you think this is a mistake." icon="ban">
      <RouterLink to="/home" class="btn">Go to my home page</RouterLink>
    </EmptyState>
  </div>
</template>
