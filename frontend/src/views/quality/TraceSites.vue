<script setup lang="ts">
import type { TraceSite } from '@/api/types'
import DataTable from '@/components/DataTable.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { formatDate, formatNumber } from '@/utils/format'

defineProps<{ sites: TraceSite[]; emptyTitle?: string }>()

const columns: Column[] = [
  { key: 'siteName', label: 'Site' },
  { key: 'kind', label: 'Kind', optional: true },
  { key: 'regionName', label: 'Region', optional: true },
  { key: 'quantityReceived', label: 'Received', align: 'right' },
  { key: 'currentQuantity', label: 'Still on site', align: 'right' },
  { key: 'lastReceptionDate', label: 'Last reception', optional: true },
]
</script>

<template>
  <DataTable
    :columns="columns"
    :rows="sites"
    :row-key="(row) => row.siteId"
    :empty-title="emptyTitle ?? 'This batch has not reached any site'"
    :row-class="(row) => (row.currentQuantity > 0 ? 'row-warning' : undefined)"
  >
    <template #cell-siteName="{ row }"><strong>{{ row.siteName }}</strong><div class="faint">{{ row.country ?? '' }}</div></template>
    <template #cell-kind="{ row }"><StatusBadge kind="siteKind" :value="row.kind" /></template>
    <template #cell-quantityReceived="{ row }">{{ formatNumber(row.quantityReceived) }}</template>
    <template #cell-currentQuantity="{ row }"><strong>{{ formatNumber(row.currentQuantity) }}</strong></template>
    <template #cell-lastReceptionDate="{ row }">{{ formatDate(row.lastReceptionDate) }}</template>
  </DataTable>
</template>
