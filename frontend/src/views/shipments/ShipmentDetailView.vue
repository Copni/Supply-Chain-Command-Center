<script setup lang="ts">
import { computed } from 'vue'
import { shipmentsApi } from '@/api/endpoints'
import type { ShipmentStatus } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumLabel, transportLabel } from '@/config/labels'
import { useAction, useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime, formatMoney, formatNumber } from '@/utils/format'

/** UC07: follow a shipment and move it through its life cycle (Dev C). */
const props = defineProps<{ id: number }>()
const session = useSessionStore()
const toast = useToastStore()
const canManage = computed(() => session.hasRole('ADMIN', 'REGIONAL_PLANNER'))

const { data, error, loading, run } = useAsync(() => shipmentsApi.get(props.id))
const change = useAction((status: ShipmentStatus) => shipmentsApi.setStatus(props.id, status))

/** Same transitions as the backend; the backend remains the reference. */
const NEXT: Record<ShipmentStatus, ShipmentStatus[]> = {
  PLANNED: ['IN_TRANSIT', 'CANCELLED'],
  IN_TRANSIT: ['DELAYED', 'DELIVERED'],
  DELAYED: ['IN_TRANSIT', 'DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
}
const ACTION: Record<ShipmentStatus, string> = {
  PLANNED: 'Planned',
  IN_TRANSIT: 'Mark as departed',
  DELAYED: 'Report a delay',
  DELIVERED: 'Mark as delivered',
  CANCELLED: 'Cancel shipment',
}
const next = computed(() => (data.value ? NEXT[data.value.status] : []))

async function setStatus(status: ShipmentStatus) {
  if (status === 'CANCELLED' && !window.confirm('Cancel this shipment? The reserved stock will be released.')) return
  const saved = await change.execute(status)
  if (saved) {
    data.value = saved
    toast.success(`Shipment ${saved.number}: ${enumLabel('shipmentStatus', status).label.toLowerCase()}.`)
  } else if (change.error.value) {
    toast.error(change.error.value.message)
  }
}

const columns: Column[] = [
  { key: 'productName', label: 'Product' },
  { key: 'batchNumber', label: 'Batch' },
  { key: 'expiryDate', label: 'Expiry', optional: true },
  { key: 'quantity', label: 'Quantity', align: 'right' },
]
</script>

<template>
  <PageHeader :title="data ? `Shipment ${data.number}` : 'Shipment'" :back="data ? `/orders/${data.orderId}` : '/shipments'">
    <template v-if="data" #subtitle><StatusBadge kind="shipmentStatus" :value="data.status" /> · order {{ data.orderNumber }}</template>
    <template v-if="data && canManage && next.length" #actions>
      <button
        v-for="status in next"
        :key="status"
        class="btn"
        :class="{ 'btn-primary': status === 'IN_TRANSIT' || status === 'DELIVERED' }"
        type="button"
        :disabled="change.busy.value"
        @click="setStatus(status)"
      >
        {{ ACTION[status] }}
      </button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <div v-if="data.status === 'DELAYED'" class="banner banner-danger"><AppIcon name="clock" /><p>This shipment is delayed. The destination site has been alerted.</p></div>
      <div class="grid-2">
        <section class="card card-body">
          <dl class="dl">
            <dt>From</dt>
            <dd>{{ data.originSiteName ?? 'Supplier' }}</dd>
            <dt>To</dt>
            <dd>{{ data.destinationSiteName }}</dd>
            <dt>Transport</dt>
            <dd class="row"><AppIcon v-if="data.coldChain" name="snowflake" :size="14" />{{ transportLabel(data.transportType, data.coldChain) }}</dd>
            <dt>Departure</dt>
            <dd>{{ formatDate(data.date) }}</dd>
            <dt>Expected arrival</dt>
            <dd>{{ formatDateTime(data.estimatedArrival) }}</dd>
            <dt>Cost</dt>
            <dd>{{ formatMoney(data.cost) }}</dd>
          </dl>
        </section>
        <section class="card">
          <div class="card-header"><h2>Content</h2></div>
          <DataTable :columns="columns" :rows="data.lines" :row-key="(row) => row.id" empty-title="No line">
            <template #cell-batchNumber="{ row }"><code>{{ row.batchNumber }}</code></template>
            <template #cell-expiryDate="{ row }">{{ formatDate(row.expiryDate) }}</template>
            <template #cell-quantity="{ row }">{{ formatNumber(row.quantity) }}</template>
          </DataTable>
        </section>
      </div>
    </template>
  </AsyncBlock>
</template>
