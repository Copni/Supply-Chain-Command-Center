<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { stockApi } from '@/api/endpoints'
import type { Site, SiteStock, StockLine, StockLineStatus } from '@/api/types'
import { ApiError, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import EmptyState from '@/components/EmptyState.vue'
import FormField from '@/components/FormField.vue'
import KpiCard from '@/components/KpiCard.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions, transportLabel } from '@/config/labels'
import { useReferenceStore } from '@/stores/reference'
import { useSessionStore } from '@/stores/session'
import { formatDate, formatDateTime, formatNumber, relativeDays } from '@/utils/format'
import AddStockLineDialog from './AddStockLineDialog.vue'
import MovementDialog from './MovementDialog.vue'

/**
 * UC14 View Site Stock (Dev B).
 * BR1 available = quantity - reserved (0 when blocked), BR2 FEFO order and
 * BR3 status are computed by the backend; this screen only displays them.
 */
const session = useSessionStore()
const reference = useReferenceStore()
const route = useRoute()
const router = useRouter()

const isPharmacist = computed(() => session.role === 'PHARMACIST')
const canEdit = computed(() => session.hasRole('ADMIN', 'PHARMACIST'))

const sites = ref<Site[]>([])
const sitesError = ref<ApiError | null>(null)
/** True while GET /api/v1/sites is not implemented: the site is then typed by id. */
const manualSite = ref(false)
const manualSiteInput = ref<number | null>(null)
const siteId = ref<number | null>(null)
const filters = reactive({ productId: '' as string, status: '' as '' | StockLineStatus, coldChain: '' as '' | 'true' | 'false' })

const stock = ref<SiteStock | null>(null)
const error = ref<ApiError | null>(null)
const loading = ref(false)
let ticket = 0

const movementLine = ref<StockLine | null>(null)
const adding = ref(false)

const products = computed(() => reference.products ?? [])

async function loadSites() {
  sitesError.value = null
  try {
    // A2: a pharmacist without a site cannot see any stock.
    if (isPharmacist.value) {
      if (session.me?.siteId == null) return
      siteId.value = session.me.siteId
    } else {
      sites.value = (await reference.loadSites()).filter((site) => site.active)
      const fromQuery = Number(route.query.siteId)
      siteId.value = sites.value.some((site) => site.id === fromQuery) ? fromQuery : (sites.value[0]?.id ?? null)
    }
    void reference.loadProducts().catch(() => undefined)
  } catch (caught) {
    const apiError = toApiError(caught)
    if (apiError.status === 404) {
      manualSite.value = true
      const fromQuery = Number(route.query.siteId)
      manualSiteInput.value = Number.isInteger(fromQuery) && fromQuery > 0 ? fromQuery : null
      siteId.value = manualSiteInput.value
    } else {
      sitesError.value = apiError
    }
  }
}

function applyManualSite() {
  const value = Number(manualSiteInput.value)
  if (Number.isInteger(value) && value > 0) {
    if (siteId.value === value) void load()
    else siteId.value = value
  }
}

async function load() {
  if (siteId.value === null) return
  const current = ++ticket
  loading.value = true
  error.value = null
  try {
    const result = await stockApi.siteStock(siteId.value, {
      productId: filters.productId ? Number(filters.productId) : undefined,
      status: filters.status || undefined,
      coldChain: filters.coldChain === '' ? undefined : filters.coldChain === 'true',
    })
    if (current === ticket) stock.value = result
  } catch (caught) {
    // A3: never keep partial data next to an error.
    if (current === ticket) {
      stock.value = null
      error.value = toApiError(caught)
    }
  } finally {
    if (current === ticket) loading.value = false
  }
}

watch(siteId, (value) => {
  if (!isPharmacist.value && value !== null && Number(route.query.siteId) !== value) {
    void router.replace({ query: { ...route.query, siteId: value } })
  }
  void load()
})
watch(filters, () => void load())
onMounted(loadSites)

const hasFilters = computed(() => filters.productId !== '' || filters.status !== '' || filters.coldChain !== '')
function clearFilters() {
  filters.productId = ''
  filters.status = ''
  filters.coldChain = ''
}

const columns: Column[] = [
  { key: 'productName', label: 'Product' },
  { key: 'batchNumber', label: 'Batch' },
  { key: 'expiryDate', label: 'Expiry (FEFO)' },
  { key: 'quantity', label: 'On hand', align: 'right', optional: true },
  { key: 'reservedQuantity', label: 'Reserved', align: 'right', optional: true },
  { key: 'available', label: 'Available', align: 'right' },
  { key: 'threshold', label: 'Threshold', align: 'right', optional: true },
  { key: 'status', label: 'Status' },
  { key: 'actions', label: '', align: 'right' },
]

function rowClass(line: StockLine) {
  if (line.status === 'QUARANTINED' || line.status === 'EXPIRED') return 'row-danger'
  if (line.status === 'EXPIRING_SOON' || line.status === 'LOW_STOCK') return 'row-warning'
  return undefined
}

function onSaved() {
  movementLine.value = null
  adding.value = false
  void load()
}
</script>

<template>
  <PageHeader title="Site stock" subtitle="Batches held on a site, sorted by expiry date (first expired, first out).">
    <template #actions>
      <button v-if="canEdit && stock" class="btn btn-primary" type="button" @click="adding = true">
        <AppIcon name="plus" :size="16" /> Receive a new batch
      </button>
      <button class="btn" type="button" :disabled="loading || siteId === null" @click="load"><AppIcon name="refresh" :size="16" /> Refresh</button>
    </template>
  </PageHeader>

  <!-- A2: pharmacist not attached to any site -->
  <div v-if="isPharmacist && session.me?.siteId == null" class="card">
    <EmptyState
      title="No site assigned"
      message="Your account is not attached to a site, so no stock can be shown. Ask an administrator to assign you a site."
      icon="ban"
    />
  </div>

  <AsyncBlock v-else :loading="false" :error="sitesError" @retry="loadSites">
    <section class="card card-body filters">
      <FormField v-if="!isPharmacist && manualSite" label="Site ID">
        <form class="row" @submit.prevent="applyManualSite">
          <input v-model.number="manualSiteInput" class="input site-id" type="number" min="1" placeholder="e.g. 1001" />
          <button class="btn" type="submit">Show</button>
        </form>
      </FormField>
      <FormField v-else-if="!isPharmacist" label="Site">
        <select v-model.number="siteId" class="select">
          <option v-for="site in sites" :key="site.id" :value="site.id">
            {{ site.name }}{{ site.kind === 'DISTRIBUTION_CENTER' ? ' (distribution center)' : '' }}
          </option>
        </select>
      </FormField>
      <FormField label="Product">
        <select v-model="filters.productId" class="select">
          <option value="">All products</option>
          <option v-for="product in products" :key="product.id" :value="String(product.id)">{{ product.name }}</option>
        </select>
      </FormField>
      <FormField label="Status">
        <select v-model="filters.status" class="select">
          <option value="">All statuses</option>
          <option v-for="option in enumOptions('stockLineStatus')" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
      </FormField>
      <FormField label="Storage">
        <select v-model="filters.coldChain" class="select">
          <option value="">All products</option>
          <option value="true">Cold chain (2–8 °C)</option>
          <option value="false">Room temperature</option>
        </select>
      </FormField>
      <button v-if="hasFilters" class="btn btn-ghost" type="button" @click="clearFilters">Clear filters</button>
    </section>

    <div v-if="manualSite && !isPharmacist" class="banner banner-info" role="status">
      <AppIcon name="info" />
      <p>The site list (<code>GET /api/v1/sites</code>) is not available yet, so enter a site ID by hand.</p>
    </div>

    <div v-if="siteId === null && !isPharmacist" class="card">
      <EmptyState v-if="manualSite" title="Choose a site" message="Enter the ID of a site to see its stock." />
      <EmptyState v-else title="No active site" message="Create a site in the reference data first." />
    </div>

    <AsyncBlock v-else :loading="loading" :error="error" :has-data="!!stock" @retry="load">
      <template v-if="stock">
        <!-- A4: data not synchronised recently -->
        <div v-if="stock.stale" class="banner banner-warning" role="status">
          <AppIcon name="clock" />
          <p>
            <strong>Data may be out of date.</strong>
            Last synchronisation of {{ stock.siteName }}: {{ stock.lastSyncAt ? formatDateTime(stock.lastSyncAt) : 'never' }}.
          </p>
        </div>

        <div class="grid-4">
          <KpiCard label="Stock lines" :value="stock.summary.batchCount" icon="boxes" tone="info" />
          <KpiCard label="Available units" :value="formatNumber(stock.summary.availableUnits)" icon="check" tone="success" />
          <KpiCard label="Expiring within 30 days" :value="stock.summary.expiringSoon" icon="clock" :tone="stock.summary.expiringSoon ? 'warning' : 'neutral'" />
          <KpiCard label="Below threshold" :value="stock.summary.lowStock" icon="alert" :tone="stock.summary.lowStock ? 'warning' : 'neutral'" :hint="stock.summary.expired ? `${stock.summary.expired} expired line(s)` : undefined" />
        </div>

        <section class="card">
          <div class="card-header">
            <h2>{{ stock.siteName }}</h2>
            <span class="faint">· {{ stock.lines.length }} line(s)</span>
          </div>
          <DataTable :columns="columns" :rows="stock.lines" :row-key="(line) => line.stockId" :row-class="rowClass">
            <template #empty>
              <!-- A5: empty site, or no line matches the filters -->
              <EmptyState
                v-if="hasFilters"
                title="No line matches these filters"
                message="Change or clear the filters to see more stock."
                icon="search"
              >
                <button class="btn" type="button" @click="clearFilters">Clear filters</button>
              </EmptyState>
              <EmptyState v-else title="This site has no stock" message="No batch is currently held on this site." />
            </template>
            <template #cell-productName="{ row }">
              <div class="row product">
                <strong>{{ row.productName }}</strong>
                <span v-if="row.coldChain" class="cold" title="Cold chain product"><AppIcon name="snowflake" :size="14" /></span>
              </div>
            </template>
            <template #cell-batchNumber="{ row }">
              <code>{{ row.batchNumber }}</code>
              <div v-if="row.batchStatus !== 'AVAILABLE'"><StatusBadge kind="batchStatus" :value="row.batchStatus" /></div>
            </template>
            <template #cell-expiryDate="{ row }">
              <span class="nowrap">{{ formatDate(row.expiryDate) }}</span>
              <div class="faint">{{ relativeDays(row.expiryDate) }}</div>
            </template>
            <template #cell-quantity="{ row }">{{ formatNumber(row.quantity) }}</template>
            <template #cell-reservedQuantity="{ row }">{{ formatNumber(row.reservedQuantity) }}</template>
            <template #cell-available="{ row }"><strong>{{ formatNumber(row.available) }}</strong></template>
            <template #cell-threshold="{ row }">{{ formatNumber(row.threshold) }}</template>
            <template #cell-status="{ row }"><StatusBadge kind="stockLineStatus" :value="row.status" /></template>
            <template #cell-actions="{ row }">
              <div class="row actions">
                <button v-if="canEdit" class="btn btn-sm" type="button" @click="movementLine = row">Movement</button>
                <RouterLink class="btn btn-sm btn-ghost" :to="`/stock/${row.stockId}/movements`">History</RouterLink>
              </div>
            </template>
          </DataTable>
        </section>

        <section class="card">
          <div class="card-header">
            <h2>Incoming deliveries</h2>
            <span class="spacer" />
            <RouterLink :to="{ path: '/deliveries', query: { siteId: stock.siteId } }" class="btn btn-sm btn-ghost">See all</RouterLink>
          </div>
          <div v-if="!stock.incomingDeliveries.length" class="card-body muted">No delivery is expected on this site.</div>
          <ul v-else class="deliveries">
            <li v-for="item in stock.incomingDeliveries" :key="item.id">
              <AppIcon name="truck" class="faint" />
              <div>
                <strong>{{ item.number }}</strong>
                <span class="muted"> from {{ item.originSiteName ?? 'supplier' }} · {{ transportLabel(item.transportType, item.coldChain) }}</span>
                <div class="faint">Expected {{ formatDateTime(item.estimatedArrival) }}</div>
              </div>
              <span class="spacer" />
              <StatusBadge kind="shipmentStatus" :value="item.status" />
            </li>
          </ul>
        </section>
      </template>
    </AsyncBlock>
  </AsyncBlock>

  <MovementDialog v-if="movementLine" :line="movementLine" @close="movementLine = null" @saved="onSaved" />
  <AddStockLineDialog v-if="adding && siteId !== null" :site-id="siteId" @close="adding = false" @saved="onSaved" />
</template>

<style scoped>
.site-id {
  width: 120px;
}
.product {
  flex-wrap: nowrap;
  gap: 6px;
}
.cold {
  color: var(--info);
  display: inline-flex;
}
.actions {
  justify-content: flex-end;
  flex-wrap: nowrap;
}
.deliveries {
  list-style: none;
  margin: 0;
  padding: 0;
}
.deliveries li {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  border-bottom: 1px solid var(--border);
}
.deliveries li:last-child {
  border-bottom: none;
}
</style>
