<script setup lang="ts">
import { computed, ref } from 'vue'
import { auditApi } from '@/api/endpoints'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import type { Column } from '@/components/table'
import { useAsync } from '@/composables/useAsync'
import { downloadCsv } from '@/utils/csv'
import { formatDateTime } from '@/utils/format'

/** Audit trail of sensitive actions (Dev D). */
const { data, error, loading, run } = useAsync(() => auditApi.list({ limit: 500 }))
const search = ref('')

const rows = computed(() => {
  const text = search.value.trim().toLowerCase()
  if (!data.value || !text) return data.value ?? []
  return data.value.filter((row) => [row.action, row.details, row.authorName, row.targetName].some((value) => value?.toLowerCase().includes(text)))
})

function exportCsv() {
  downloadCsv(`audit-trail.csv`, rows.value, [
    { label: 'Date', value: (row) => row.date },
    { label: 'Action', value: (row) => row.action },
    { label: 'Details', value: (row) => row.details },
    { label: 'Author', value: (row) => row.authorName },
    { label: 'Target', value: (row) => row.targetName },
  ])
}

const columns: Column[] = [
  { key: 'date', label: 'Date' },
  { key: 'action', label: 'Action' },
  { key: 'details', label: 'Details' },
  { key: 'authorName', label: 'By', optional: true },
  { key: 'targetName', label: 'Target user', optional: true },
]
</script>

<template>
  <PageHeader title="Audit trail" subtitle="Who did what, and when.">
    <template #actions>
      <button class="btn" type="button" :disabled="!rows.length" @click="exportCsv"><AppIcon name="download" :size="16" /> Export CSV</button>
    </template>
  </PageHeader>

  <section class="card card-body filters">
    <FormField label="Search"><input v-model="search" class="input" type="search" placeholder="Action, user, details" /></FormField>
  </section>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section class="card">
      <DataTable :columns="columns" :rows="rows" :row-key="(row) => row.id" empty-title="No entry">
        <template #cell-date="{ row }"><span class="nowrap">{{ formatDateTime(row.date) }}</span></template>
        <template #cell-action="{ row }"><code>{{ row.action }}</code></template>
        <template #cell-details="{ row }">{{ row.details ?? '—' }}</template>
        <template #cell-targetName="{ row }">{{ row.targetName ?? '—' }}</template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>
