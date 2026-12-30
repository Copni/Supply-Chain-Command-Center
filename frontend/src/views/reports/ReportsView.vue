<script setup lang="ts">
import { computed, ref } from 'vue'
import { reportsApi } from '@/api/endpoints'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import type { Column } from '@/components/table'
import { useAsync } from '@/composables/useAsync'
import { downloadCsv } from '@/utils/csv'
import { formatDate, formatDateTime, formatNumber, todayIso } from '@/utils/format'

/**
 * F6 legacy report (Dev B): batches destroyed after expiry, rebuilt from the
 * stock movements (negative ADJUSTMENT on an expired batch).
 */
const from = ref(todayIso(-90))
const to = ref(todayIso())
const invalidRange = computed(() => !!from.value && !!to.value && from.value > to.value)

const { data, error, loading, run } = useAsync(() => reportsApi.expiredBatches({ from: from.value || undefined, to: to.value || undefined }))

function generate() {
  if (!invalidRange.value) void run()
}

const total = computed(() => data.value?.reduce((sum, row) => sum + row.quantity, 0) ?? 0)

function exportCsv() {
  if (!data.value) return
  downloadCsv(`expired-batches_${from.value}_${to.value}.csv`, data.value, [
    { label: 'Batch', value: (row) => row.batchNumber },
    { label: 'Product', value: (row) => row.productName },
    { label: 'Site', value: (row) => row.siteName },
    { label: 'Expiry date', value: (row) => row.expiryDate },
    { label: 'Quantity destroyed', value: (row) => row.quantity },
    { label: 'Destroyed at', value: (row) => row.disposedAt },
  ])
}

const columns: Column[] = [
  { key: 'batchNumber', label: 'Batch' },
  { key: 'productName', label: 'Product' },
  { key: 'siteName', label: 'Site' },
  { key: 'expiryDate', label: 'Expired on', optional: true },
  { key: 'quantity', label: 'Destroyed', align: 'right' },
  { key: 'disposedAt', label: 'Destroyed at', optional: true },
]
</script>

<template>
  <PageHeader title="Compliance reports" subtitle="Batches destroyed after expiry, for the regulatory register.">
    <template #actions>
      <button class="btn" type="button" :disabled="!data?.length" @click="exportCsv"><AppIcon name="download" :size="16" /> Export CSV</button>
    </template>
  </PageHeader>

  <form class="card card-body filters" @submit.prevent="generate">
    <FormField label="From"><input v-model="from" class="input" type="date" /></FormField>
    <FormField label="To" :error="invalidRange ? 'The end date is before the start date.' : undefined"><input v-model="to" class="input" type="date" :aria-invalid="invalidRange" /></FormField>
    <button class="btn btn-primary" type="submit" :disabled="invalidRange || loading">Generate</button>
  </form>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <div class="card-header">
        <h2>Expired batches destroyed</h2>
        <span class="faint">· {{ data.length }} line(s), {{ formatNumber(total) }} unit(s)</span>
      </div>
      <DataTable :columns="columns" :rows="data" :row-key="(row) => `${row.batchNumber}-${row.siteName}-${row.disposedAt}`" empty-title="Nothing destroyed in this period">
        <template #cell-batchNumber="{ row }"><code>{{ row.batchNumber }}</code></template>
        <template #cell-expiryDate="{ row }">{{ formatDate(row.expiryDate) }}</template>
        <template #cell-quantity="{ row }">{{ formatNumber(row.quantity) }}</template>
        <template #cell-disposedAt="{ row }">{{ formatDateTime(row.disposedAt) }}</template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>
