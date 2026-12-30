<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { traceApi } from '@/api/endpoints'
import type { BatchTrace } from '@/api/types'
import { ApiError, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { transportLabel } from '@/config/labels'
import { useSessionStore } from '@/stores/session'
import { formatDate, formatDateTime, formatNumber } from '@/utils/format'
import TraceSites from './TraceSites.vue'

/** Batch traceability, first step of UC11 (Dev D): where did a batch go? */
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const canRecall = computed(() => session.role === 'QUALITY')

const number = ref(typeof route.query.number === 'string' ? route.query.number : '')
const trace = ref<BatchTrace | null>(null)
const error = ref<ApiError | null>(null)
const loading = ref(false)

async function search() {
  const value = number.value.trim()
  if (!value) return
  void router.replace({ query: { number: value } })
  loading.value = true
  error.value = null
  try {
    trace.value = await traceApi.trace(value)
  } catch (caught) {
    trace.value = null
    error.value = toApiError(caught)
  } finally {
    loading.value = false
  }
}
onMounted(() => {
  if (number.value) void search()
})

const totalOnSites = computed(() => trace.value?.sites.reduce((sum, site) => sum + site.currentQuantity, 0) ?? 0)

const shipmentColumns: Column[] = [
  { key: 'number', label: 'Shipment' },
  { key: 'route', label: 'Route' },
  { key: 'transportType', label: 'Transport', optional: true },
  { key: 'date', label: 'Departure', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader title="Batch traceability" subtitle="Find every site and shipment a batch went through." />

  <form class="card card-body row search" @submit.prevent="search">
    <input v-model="number" class="input" type="search" placeholder="Batch number, e.g. LOT-INS-2401" aria-label="Batch number" />
    <button class="btn btn-primary" type="submit" :disabled="!number.trim() || loading"><AppIcon name="search" :size="16" /> Trace</button>
  </form>

  <div v-if="!trace && !error && !loading" class="card">
    <EmptyState title="Enter a batch number" message="The search shows the sites that received the batch, what is still there, and the shipments that carried it." icon="route" />
  </div>

  <AsyncBlock v-else :loading="loading" :error="error" :has-data="!!trace" @retry="search">
    <template v-if="trace">
      <section class="card card-body">
        <div class="row">
          <h2>{{ trace.productName }}</h2>
          <code>{{ trace.batchNumber }}</code>
          <StatusBadge kind="batchStatus" :value="trace.status" />
          <span v-if="trace.temperatureSensitive" class="row muted"><AppIcon name="snowflake" :size="14" /> Cold chain</span>
          <span class="spacer" />
          <RouterLink
            v-if="canRecall && trace.status !== 'RECALLED'"
            :to="{ path: '/recalls/new', query: { batchId: trace.batchId } }"
            class="btn btn-danger"
          >
            <AppIcon name="siren" :size="16" /> Trigger a recall
          </RouterLink>
        </div>
        <p class="muted" style="margin-top: 8px">
          Expires {{ formatDate(trace.expiryDate) }} · {{ trace.sites.length }} site(s) reached ·
          <strong>{{ formatNumber(totalOnSites) }}</strong> unit(s) still on sites
        </p>
      </section>

      <section class="card">
        <div class="card-header"><h2>Sites</h2></div>
        <TraceSites :sites="trace.sites" />
      </section>

      <section class="card">
        <div class="card-header"><h2>Shipments</h2></div>
        <DataTable
          :columns="shipmentColumns"
          :rows="trace.shipments"
          :row-key="(row) => row.id"
          empty-title="No shipment carried this batch"
          clickable
          @row-click="(row) => $router.push(`/shipments/${row.id}`)"
        >
          <template #cell-number="{ row }"><strong>{{ row.number }}</strong></template>
          <template #cell-route="{ row }">{{ row.originSiteName ?? 'Supplier' }} → {{ row.destinationSiteName }}</template>
          <template #cell-transportType="{ row }">{{ transportLabel(row.transportType, row.coldChain) }}</template>
          <template #cell-date="{ row }">{{ formatDateTime(row.date) }}</template>
          <template #cell-status="{ row }"><StatusBadge kind="shipmentStatus" :value="row.status" /></template>
        </DataTable>
      </section>
    </template>
  </AsyncBlock>
</template>

<style scoped>
.search {
  flex-wrap: nowrap;
}
</style>
