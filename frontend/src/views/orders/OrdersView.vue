<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ordersApi } from '@/api/endpoints'
import type { OrderStatus } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions } from '@/config/labels'
import { useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { formatDate, formatNumber } from '@/utils/format'

/** UC06 View Orders (Dev A). The backend filters orders to the user's scope. */
const session = useSessionStore()
const canCreate = computed(() => session.hasRole('ADMIN', 'REGIONAL_PLANNER'))
const status = ref<'' | OrderStatus>('')
const search = ref('')

const { data, error, loading, run } = useAsync(() => ordersApi.list({ status: status.value || undefined }))
watch(status, () => void run())

const rows = computed(() => {
  const text = search.value.trim().toLowerCase()
  if (!data.value || !text) return data.value ?? []
  return data.value.filter(
    (order) =>
      order.number.toLowerCase().includes(text) ||
      order.destinationSiteName.toLowerCase().includes(text) ||
      order.suppliers.some((supplier) => supplier.name.toLowerCase().includes(text)),
  )
})

const columns: Column[] = [
  { key: 'number', label: 'Order' },
  { key: 'date', label: 'Date', optional: true },
  { key: 'destinationSiteName', label: 'Destination' },
  { key: 'type', label: 'Type', optional: true },
  { key: 'wantedDate', label: 'Wanted by' },
  { key: 'totalQuantity', label: 'Units', align: 'right', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader title="Orders" subtitle="Orders visible in your scope.">
    <template #actions>
      <RouterLink v-if="canCreate" to="/orders/new" class="btn btn-primary"><AppIcon name="plus" :size="16" /> New order</RouterLink>
    </template>
  </PageHeader>

  <section class="card card-body filters">
    <FormField label="Search">
      <input v-model="search" class="input" type="search" placeholder="Number, site or supplier" />
    </FormField>
    <FormField label="Status">
      <select v-model="status" class="select">
        <option value="">All statuses</option>
        <option v-for="option in enumOptions('orderStatus')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
  </section>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section class="card">
      <DataTable
        :columns="columns"
        :rows="rows"
        :row-key="(row) => row.id"
        empty-title="No order"
        :empty-message="search || status ? 'No order matches these filters.' : 'No order in your scope yet.'"
        clickable
        @row-click="(row) => $router.push(`/orders/${row.id}`)"
      >
        <template #cell-number="{ row }"><strong>{{ row.number }}</strong><div class="faint">{{ row.lineCount }} line(s)</div></template>
        <template #cell-date="{ row }"><span class="nowrap">{{ formatDate(row.date) }}</span></template>
        <template #cell-type="{ row }"><StatusBadge kind="orderType" :value="row.type" /></template>
        <template #cell-wantedDate="{ row }"><span class="nowrap">{{ formatDate(row.wantedDate) }}</span></template>
        <template #cell-totalQuantity="{ row }">{{ formatNumber(row.totalQuantity) }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="orderStatus" :value="row.status" /></template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>
