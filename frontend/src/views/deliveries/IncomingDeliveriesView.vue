<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shipmentsApi } from '@/api/endpoints'
import type { ShipmentSummary, Site } from '@/api/types'
import { ApiError, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import EmptyState from '@/components/EmptyState.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { transportLabel } from '@/config/labels'
import { useReferenceStore } from '@/stores/reference'
import { useSessionStore } from '@/stores/session'
import { formatDateTime, relativeDays } from '@/utils/format'

/** UC09 View Incoming Deliveries (Dev C). */
const session = useSessionStore()
const reference = useReferenceStore()
const route = useRoute()
const router = useRouter()
const isPharmacist = computed(() => session.role === 'PHARMACIST')

const sites = ref<Site[]>([])
const siteId = ref<number | null>(null)
const rows = ref<ShipmentSummary[] | null>(null)
const error = ref<ApiError | null>(null)
const loading = ref(false)

async function init() {
  error.value = null
  try {
    if (isPharmacist.value) {
      siteId.value = session.me?.siteId ?? null
    } else {
      sites.value = (await reference.loadSites()).filter((site) => site.active)
      const fromQuery = Number(route.query.siteId)
      siteId.value = sites.value.some((site) => site.id === fromQuery) ? fromQuery : (sites.value[0]?.id ?? null)
    }
  } catch (caught) {
    error.value = toApiError(caught)
  }
}

async function load() {
  if (siteId.value === null) return
  loading.value = true
  error.value = null
  try {
    rows.value = await shipmentsApi.incoming(siteId.value)
  } catch (caught) {
    rows.value = null
    error.value = toApiError(caught)
  } finally {
    loading.value = false
  }
}

watch(siteId, (value) => {
  if (!isPharmacist.value && value !== null) void router.replace({ query: { siteId: value } })
  void load()
})
onMounted(init)

const columns: Column[] = [
  { key: 'number', label: 'Shipment' },
  { key: 'originSiteName', label: 'From' },
  { key: 'transportType', label: 'Transport', optional: true },
  { key: 'estimatedArrival', label: 'Expected arrival' },
  { key: 'lineCount', label: 'Lines', align: 'right', optional: true },
  { key: 'status', label: 'Status' },
]
</script>

<template>
  <PageHeader title="Incoming deliveries" subtitle="Shipments planned or on their way to the site.">
    <template #actions>
      <button class="btn" type="button" :disabled="loading || siteId === null" @click="load"><AppIcon name="refresh" :size="16" /> Refresh</button>
    </template>
  </PageHeader>

  <div v-if="isPharmacist && siteId === null" class="card">
    <EmptyState title="No site assigned" message="Your account is not attached to a site. Ask an administrator to assign you one." icon="ban" />
  </div>
  <template v-else>
    <section v-if="!isPharmacist" class="card card-body filters">
      <FormField label="Destination site">
        <select v-model.number="siteId" class="select">
          <option v-for="site in sites" :key="site.id" :value="site.id">{{ site.name }}</option>
        </select>
      </FormField>
    </section>

    <AsyncBlock :loading="loading" :error="error" :has-data="!!rows" @retry="rows ? load() : init()">
      <section v-if="rows" class="card">
        <DataTable
          :columns="columns"
          :rows="rows"
          :row-key="(row) => row.id"
          :row-class="(row) => (row.status === 'DELAYED' ? 'row-danger' : undefined)"
          empty-title="No delivery expected"
          empty-message="Nothing is planned or in transit to this site."
          clickable
          @row-click="(row) => $router.push(`/shipments/${row.id}`)"
        >
          <template #cell-number="{ row }"><strong>{{ row.number }}</strong><div class="faint">Order {{ row.orderNumber }}</div></template>
          <template #cell-originSiteName="{ row }">{{ row.originSiteName ?? 'Supplier' }}</template>
          <template #cell-transportType="{ row }">
            <span class="row nowrap"><AppIcon v-if="row.coldChain" name="snowflake" :size="14" />{{ transportLabel(row.transportType, row.coldChain) }}</span>
          </template>
          <template #cell-estimatedArrival="{ row }">
            <span class="nowrap">{{ formatDateTime(row.estimatedArrival) }}</span>
            <div v-if="row.estimatedArrival" class="faint">{{ relativeDays(row.estimatedArrival.slice(0, 10)) }}</div>
          </template>
          <template #cell-status="{ row }"><StatusBadge kind="shipmentStatus" :value="row.status" /></template>
        </DataTable>
      </section>
    </AsyncBlock>
  </template>
</template>
