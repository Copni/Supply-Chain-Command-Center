<script setup lang="ts">
import { dashboardApi } from '@/api/endpoints'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import KpiCard from '@/components/KpiCard.vue'
import PageHeader from '@/components/PageHeader.vue'
import type { Column } from '@/components/table'
import { useAsync } from '@/composables/useAsync'
import { formatDate, formatNumber, relativeDays } from '@/utils/format'

/** UC08 View Dashboard, reduced to four indicators. */
const { data, error, loading, run } = useAsync(() => dashboardApi.get())

const lowColumns: Column[] = [
  { key: 'siteName', label: 'Site' },
  { key: 'productName', label: 'Product' },
  { key: 'batchNumber', label: 'Batch', optional: true },
  { key: 'available', label: 'Available', align: 'right' },
  { key: 'threshold', label: 'Threshold', align: 'right', optional: true },
]
const expiryColumns: Column[] = [
  { key: 'siteName', label: 'Site' },
  { key: 'productName', label: 'Product' },
  { key: 'batchNumber', label: 'Batch', optional: true },
  { key: 'expiryDate', label: 'Expires' },
  { key: 'available', label: 'Available', align: 'right' },
]
</script>

<template>
  <PageHeader title="Dashboard" :subtitle="data ? `Scope: ${data.scope}` : 'Key indicators of the network'">
    <template #actions>
      <button class="btn" type="button" :disabled="loading" @click="run">Refresh</button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <div class="grid-4">
        <KpiCard label="Low-stock lines" :value="data.indicators.lowStockLines" icon="boxes" :tone="data.indicators.lowStockLines ? 'warning' : 'success'" />
        <KpiCard label="Batches expiring soon" :value="data.indicators.expiringSoonBatches" icon="clock" :tone="data.indicators.expiringSoonBatches ? 'warning' : 'success'" hint="Within 30 days" />
        <KpiCard label="Shipments in progress" :value="data.indicators.shipmentsInProgress" icon="truck" tone="info" to="/shipments" />
        <KpiCard label="Open alerts" :value="data.indicators.openAlerts" icon="bell" :tone="data.indicators.openAlerts ? 'danger' : 'success'" to="/alerts" />
      </div>

      <div class="grid-2">
        <section class="card">
          <div class="card-header"><h2>Below threshold</h2></div>
          <DataTable
            :columns="lowColumns"
            :rows="data.lowStock"
            :row-key="(row) => row.stockId"
            empty-title="No line below its threshold"
            clickable
            @row-click="(row) => $router.push({ path: '/stock', query: { siteId: row.siteId } })"
          >
            <template #cell-available="{ row }"><strong class="num">{{ formatNumber(row.available) }}</strong></template>
          </DataTable>
        </section>
        <section class="card">
          <div class="card-header"><h2>Expiring soon (FEFO)</h2></div>
          <DataTable
            :columns="expiryColumns"
            :rows="data.expiringSoon"
            :row-key="(row) => row.stockId"
            empty-title="No batch expires within 30 days"
            clickable
            @row-click="(row) => $router.push({ path: '/stock', query: { siteId: row.siteId } })"
          >
            <template #cell-expiryDate="{ row }">
              <span class="nowrap">{{ formatDate(row.expiryDate) }}</span>
              <div class="faint">{{ relativeDays(row.expiryDate) }}</div>
            </template>
            <template #cell-available="{ row }">{{ formatNumber(row.available) }}</template>
          </DataTable>
        </section>
      </div>
    </template>
  </AsyncBlock>
</template>
