<script setup lang="ts">
import { ref, watch } from 'vue'
import { shipmentsApi } from '@/api/endpoints'
import type { ShipmentStatus } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions, transportLabel } from '@/config/labels'
import { useAsync } from '@/composables/useAsync'
import { formatDateTime, formatMoney } from '@/utils/format'

/** UC07 Manage Shipment: list (Dev C). Shipments are created from a confirmed order. */
const status = ref<'' | ShipmentStatus>('')
const { data, error, loading, run } = useAsync(() => shipmentsApi.list({ status: status.value || undefined }))
watch(status, () => void run())

const columns: Column[] = [
  { key: 'number', label: 'Shipment' },
  { key: 'route', label: 'Route' },
  { key: 'transportType', label: 'Transport', optional: true },
  { key: 'estimatedArrival', label: 'Expected arrival', optional: true },
  { key: 'cost', label: 'Cost', align: 'right', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader title="Shipments" subtitle="To plan a shipment, open a confirmed order and choose “Plan shipment”." />

  <section class="card card-body filters">
    <FormField label="Status">
      <select v-model="status" class="select">
        <option value="">All statuses</option>
        <option v-for="option in enumOptions('shipmentStatus')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
  </section>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable
        :columns="columns"
        :rows="data"
        :row-key="(row) => row.id"
        :row-class="(row) => (row.status === 'DELAYED' ? 'row-danger' : undefined)"
        empty-title="No shipment"
        clickable
        @row-click="(row) => $router.push(`/shipments/${row.id}`)"
      >
        <template #cell-number="{ row }"><strong>{{ row.number }}</strong><div class="faint">Order {{ row.orderNumber }}</div></template>
        <template #cell-route="{ row }">{{ row.originSiteName ?? 'Supplier' }} → {{ row.destinationSiteName }}</template>
        <template #cell-transportType="{ row }">
          <span class="row nowrap"><AppIcon v-if="row.coldChain" name="snowflake" :size="14" />{{ transportLabel(row.transportType, row.coldChain) }}</span>
        </template>
        <template #cell-estimatedArrival="{ row }"><span class="nowrap">{{ formatDateTime(row.estimatedArrival) }}</span></template>
        <template #cell-cost="{ row }">{{ formatMoney(row.cost) }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="shipmentStatus" :value="row.status" /></template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>
