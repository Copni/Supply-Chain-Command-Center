<script setup lang="ts">
import { computed, ref } from 'vue'
import { stockApi } from '@/api/endpoints'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { formatDate, formatDateTime, formatNumber } from '@/utils/format'
import MovementDialog from './MovementDialog.vue'

/** UC03: history of one stock line. The sum of the movements equals the quantity on hand. */
const props = defineProps<{ stockId: number }>()
const session = useSessionStore()
const canEdit = computed(() => session.hasRole('ADMIN', 'PHARMACIST'))
const recording = ref(false)

const { data, error, loading, run } = useAsync(async () => {
  const [line, movements] = await Promise.all([stockApi.line(props.stockId), stockApi.movements(props.stockId)])
  return { line, movements }
})

function signed(type: string, quantity: number) {
  const value = type === 'OUT' ? -quantity : quantity
  return `${value > 0 ? '+' : ''}${formatNumber(value)}`
}

const columns: Column[] = [
  { key: 'date', label: 'Date' },
  { key: 'type', label: 'Type' },
  { key: 'quantity', label: 'Quantity', align: 'right' },
  { key: 'reason', label: 'Reason' },
  { key: 'userName', label: 'By', optional: true },
]

function onSaved() {
  recording.value = false
  void run()
}
</script>

<template>
  <PageHeader
    title="Stock movements"
    :subtitle="data ? `${data.line.productName} · batch ${data.line.batchNumber} · ${data.line.siteName}` : undefined"
    :back="data ? `/stock?siteId=${data.line.siteId}` : '/stock'"
  >
    <template #actions>
      <button v-if="canEdit && data" class="btn btn-primary" type="button" @click="recording = true"><AppIcon name="plus" :size="16" /> New movement</button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <section class="card card-body">
        <dl class="dl">
          <dt>On hand</dt>
          <dd><strong>{{ formatNumber(data.line.quantity) }}</strong> (reserved {{ formatNumber(data.line.reservedQuantity) }}, available {{ formatNumber(data.line.available) }})</dd>
          <dt>Expiry</dt>
          <dd>{{ formatDate(data.line.expiryDate) }}</dd>
          <dt>Status</dt>
          <dd><StatusBadge kind="stockLineStatus" :value="data.line.status" /></dd>
          <dt>Last update</dt>
          <dd>{{ formatDateTime(data.line.lastUpdate) }}</dd>
        </dl>
      </section>
      <section class="card">
        <div class="card-header"><h2>History</h2><span class="faint">· {{ data.movements.length }} movement(s)</span></div>
        <DataTable :columns="columns" :rows="data.movements" :row-key="(row) => row.id" empty-title="No movement recorded yet">
          <template #cell-date="{ row }"><span class="nowrap">{{ formatDateTime(row.date) }}</span></template>
          <template #cell-type="{ row }"><StatusBadge kind="movementType" :value="row.type" /></template>
          <template #cell-quantity="{ row }"><strong>{{ signed(row.type, row.quantity) }}</strong></template>
          <template #cell-reason="{ row }">{{ row.reason ?? '—' }}</template>
        </DataTable>
      </section>
    </template>
  </AsyncBlock>

  <MovementDialog v-if="recording && data" :line="data.line" @close="recording = false" @saved="onSaved" />
</template>
