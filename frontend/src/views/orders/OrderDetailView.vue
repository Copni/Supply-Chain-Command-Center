<script setup lang="ts">
import { computed, ref } from 'vue'
import { ordersApi } from '@/api/endpoints'
import type { OrderStatus } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { transportLabel } from '@/config/labels'
import { useAction, useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime, formatMoney, formatNumber } from '@/utils/format'

/** UC06 order detail + status changes of manual orders (CMD, Dev B). */
const props = defineProps<{ id: number }>()
const session = useSessionStore()
const toast = useToastStore()
const canManage = computed(() => session.hasRole('ADMIN', 'REGIONAL_PLANNER'))

const { data, error, loading, run } = useAsync(() => ordersApi.get(props.id))
const change = useAction((status: OrderStatus) => ordersApi.setStatus(props.id, status))
const confirmCancel = ref(false)

const hasActiveShipment = computed(() => data.value?.shipments.some((shipment) => shipment.status !== 'CANCELLED') ?? false)
const coldChain = computed(() => data.value?.lines.some((line) => line.temperatureSensitive) ?? false)

async function setStatus(status: OrderStatus) {
  const saved = await change.execute(status)
  confirmCancel.value = false
  if (saved) {
    data.value = saved
    toast.success(`Order ${saved.number} is now ${status.toLowerCase().replace('_', ' ')}.`)
  } else if (change.error.value) {
    toast.error(change.error.value.message)
  }
}

const lineColumns: Column[] = [
  { key: 'productName', label: 'Product' },
  { key: 'quantity', label: 'Quantity', align: 'right' },
  { key: 'unitPrice', label: 'Unit price', align: 'right', optional: true },
]
const shipmentColumns: Column[] = [
  { key: 'number', label: 'Shipment' },
  { key: 'transportType', label: 'Transport' },
  { key: 'estimatedArrival', label: 'Expected arrival', optional: true },
  { key: 'cost', label: 'Cost', align: 'right', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader :title="data ? `Order ${data.number}` : 'Order'" back="/orders">
    <template v-if="data" #subtitle>
      <StatusBadge kind="orderStatus" :value="data.status" /> · {{ data.destinationSiteName }}
    </template>
    <template v-if="data && canManage" #actions>
      <button v-if="data.status === 'CREATED'" class="btn btn-primary" type="button" :disabled="change.busy.value" @click="setStatus('CONFIRMED')">
        <AppIcon name="check" :size="16" /> Confirm
      </button>
      <RouterLink v-if="data.status === 'CONFIRMED' && !hasActiveShipment" :to="`/orders/${data.id}/plan`" class="btn btn-primary">
        <AppIcon name="truck" :size="16" /> Plan shipment
      </RouterLink>
      <button v-if="['CREATED', 'CONFIRMED', 'IN_PROGRESS'].includes(data.status)" class="btn" type="button" @click="confirmCancel = true">Cancel order</button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <div v-if="data.status === 'CREATED'" class="banner banner-info"><AppIcon name="info" /><p>Confirm the order before planning its shipment.</p></div>
      <div class="grid-2">
        <section class="card card-body">
          <h2>Details</h2>
          <dl class="dl" style="margin-top: 12px">
            <dt>Type</dt>
            <dd><StatusBadge kind="orderType" :value="data.type" /></dd>
            <dt>Ordered on</dt>
            <dd>{{ formatDate(data.date) }}</dd>
            <dt>Wanted by</dt>
            <dd>{{ formatDate(data.wantedDate) }}</dd>
            <dt>Destination</dt>
            <dd>{{ data.destinationSiteName }}</dd>
            <dt>Suppliers</dt>
            <dd>{{ data.suppliers.map((supplier) => supplier.name).join(', ') || '—' }}</dd>
            <dt>Cold chain</dt>
            <dd>
              <span v-if="coldChain" class="row"><AppIcon name="snowflake" :size="14" /> Required (temperature-sensitive products)</span>
              <span v-else>Not required</span>
            </dd>
          </dl>
        </section>
        <section class="card">
          <div class="card-header"><h2>Products</h2><span class="faint">· {{ formatNumber(data.totalQuantity) }} unit(s)</span></div>
          <DataTable :columns="lineColumns" :rows="data.lines" :row-key="(row) => row.id">
            <template #cell-productName="{ row }">
              <span class="row">{{ row.productName }}<AppIcon v-if="row.temperatureSensitive" name="snowflake" :size="14" /></span>
            </template>
            <template #cell-quantity="{ row }">{{ formatNumber(row.quantity) }}</template>
            <template #cell-unitPrice="{ row }">{{ formatMoney(row.unitPrice) }}</template>
          </DataTable>
        </section>
      </div>

      <section class="card">
        <div class="card-header"><h2>Shipments</h2></div>
        <DataTable
          :columns="shipmentColumns"
          :rows="data.shipments"
          :row-key="(row) => row.id"
          empty-title="No shipment yet"
          clickable
          @row-click="(row) => $router.push(`/shipments/${row.id}`)"
        >
          <template #cell-number="{ row }"><strong>{{ row.number }}</strong></template>
          <template #cell-transportType="{ row }">{{ transportLabel(row.transportType, row.coldChain) }}</template>
          <template #cell-estimatedArrival="{ row }">{{ formatDateTime(row.estimatedArrival) }}</template>
          <template #cell-cost="{ row }">{{ formatMoney(row.cost) }}</template>
          <template #cell-status="{ row }"><StatusBadge kind="shipmentStatus" :value="row.status" /></template>
        </DataTable>
      </section>
    </template>
  </AsyncBlock>

  <ModalDialog v-if="confirmCancel && data" title="Cancel this order?" @close="confirmCancel = false">
    <p>Order <strong>{{ data.number }}</strong> will be cancelled. This cannot be undone.</p>
    <p v-if="hasActiveShipment" class="banner banner-warning"><AppIcon name="alert" /> Cancel its shipment first.</p>
    <template #footer>
      <button class="btn" type="button" @click="confirmCancel = false">Keep the order</button>
      <button class="btn btn-danger" type="button" :disabled="change.busy.value" @click="setStatus('CANCELLED')">Cancel order</button>
    </template>
  </ModalDialog>
</template>
