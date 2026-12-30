<script setup lang="ts">
import { computed } from 'vue'
import { recallsApi } from '@/api/endpoints'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { formatDateTime } from '@/utils/format'

/** UC11 Trigger Network-Wide Recall: list (Dev D). */
const session = useSessionStore()
const canCreate = computed(() => session.role === 'QUALITY')
const { data, error, loading, run } = useAsync(() => recallsApi.list())

const columns: Column[] = [
  { key: 'date', label: 'Date' },
  { key: 'batchNumber', label: 'Batch' },
  { key: 'reason', label: 'Reason', optional: true },
  { key: 'affectedSiteCount', label: 'Sites', align: 'right' },
  { key: 'triggeredByName', label: 'Triggered by', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader title="Recalls" subtitle="Network-wide withdrawals of a batch.">
    <template v-if="canCreate" #actions>
      <RouterLink to="/recalls/new" class="btn btn-danger"><AppIcon name="siren" :size="16" /> New recall</RouterLink>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable
        :columns="columns"
        :rows="data"
        :row-key="(row) => row.id"
        :row-class="(row) => (row.status === 'ACTIVE' ? 'row-danger' : undefined)"
        empty-title="No recall"
        clickable
        @row-click="(row) => $router.push(`/recalls/${row.id}`)"
      >
        <template #cell-date="{ row }"><span class="nowrap">{{ formatDateTime(row.date) }}</span></template>
        <template #cell-batchNumber="{ row }"><code>{{ row.batchNumber }}</code><div class="faint">{{ row.productName }}</div></template>
        <template #cell-reason="{ row }"><span class="reason">{{ row.reason }}</span></template>
        <template #cell-status="{ row }"><StatusBadge kind="recallStatus" :value="row.status" /></template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>

<style scoped>
.reason {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  max-width: 380px;
}
</style>
