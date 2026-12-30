<script setup lang="ts">
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div class="card">
    <EmptyState title="Page not found" message="This address does not match any screen of the application." icon="search">
      <RouterLink to="/home" class="btn">Go to my home page</RouterLink>
    </EmptyState>
  </div>
</template>
