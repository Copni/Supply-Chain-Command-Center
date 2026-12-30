<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { referenceApi } from '@/api/endpoints'
import type { Batch, BatchInput, Product, ProductInput, Region, Site, SiteInput, Supplier, SupplierInput, TransportMode, TransportModeInput } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions, transportLabel } from '@/config/labels'
import { useAction, useAsync } from '@/composables/useAsync'
import { useReferenceStore } from '@/stores/reference'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime, formatNumber } from '@/utils/format'

/** UC04 Manage Data (Dev A): sites, products, batches, suppliers and transport modes. */
type Tab = 'sites' | 'products' | 'batches' | 'suppliers' | 'transport'
const TABS: { id: Tab; label: string }[] = [
  { id: 'sites', label: 'Sites' },
  { id: 'products', label: 'Products' },
  { id: 'batches', label: 'Batches' },
  { id: 'suppliers', label: 'Suppliers' },
  { id: 'transport', label: 'Transport modes' },
]
const tab = ref<Tab>('sites')
const reference = useReferenceStore()
const toast = useToastStore()

const { data, error, loading, run } = useAsync(async () => {
  const [sites, regions, products, batches, suppliers, transportModes] = await Promise.all([
    referenceApi.sites(),
    referenceApi.regions(),
    referenceApi.products(),
    referenceApi.batches(),
    referenceApi.suppliers(),
    referenceApi.transportModes(),
  ])
  return { sites, regions, products, batches, suppliers, transportModes }
})

// ------------------------------------------------------------ one form per entity
type Editing =
  | { kind: 'sites'; id: number | null; value: SiteInput }
  | { kind: 'products'; id: number | null; value: ProductInput }
  | { kind: 'batches'; id: number | null; value: BatchInput }
  | { kind: 'suppliers'; id: number | null; value: SupplierInput }
  | { kind: 'transport'; id: number | null; value: TransportModeInput }

const editing = ref<Editing | null>(null)

function emptySite(regions: Region[]): SiteInput {
  return { name: '', address: null, postCode: null, country: 'France', active: true, kind: 'CLIENT', clientType: 'PHARMACY', capacity: null, coldStorage: null, regionId: regions[0]?.id ?? null }
}

function openNew() {
  if (!data.value) return
  const id = null
  switch (tab.value) {
    case 'sites':
      editing.value = { kind: 'sites', id, value: emptySite(data.value.regions) }
      break
    case 'products':
      editing.value = { kind: 'products', id, value: { name: '', offCode: null, temperatureSensitive: false } }
      break
    case 'batches':
      editing.value = { kind: 'batches', id, value: { batchNumber: '', offCode: null, expiryDate: '', status: 'AVAILABLE', productId: data.value.products[0]?.id ?? 0 } }
      break
    case 'suppliers':
      editing.value = { kind: 'suppliers', id, value: { name: '', codeOff: null, country: null } }
      break
    case 'transport':
      editing.value = { kind: 'transport', id, value: { type: 'ROAD', coldChain: false } }
      break
  }
  save.reset()
}

function editSite(site: Site) {
  const { id, regionName: _region, lastSyncAt: _sync, ...value } = site
  editing.value = { kind: 'sites', id, value: { ...value } }
  save.reset()
}
function editProduct(product: Product) {
  const { id, ...value } = product
  editing.value = { kind: 'products', id, value }
  save.reset()
}
function editBatch(batch: Batch) {
  const { id, productName: _name, ...value } = batch
  editing.value = { kind: 'batches', id, value }
  save.reset()
}
function editSupplier(supplier: Supplier) {
  const { id, ...value } = supplier
  editing.value = { kind: 'suppliers', id, value }
  save.reset()
}
function editTransport(mode: TransportMode) {
  const { id, ...value } = mode
  editing.value = { kind: 'transport', id, value }
  save.reset()
}

const save = useAction(async (target: Editing) => {
  const { id } = target
  switch (target.kind) {
    case 'sites':
      return id === null ? referenceApi.createSite(target.value) : referenceApi.updateSite(id, target.value)
    case 'products':
      return id === null ? referenceApi.createProduct(target.value) : referenceApi.updateProduct(id, target.value)
    case 'batches':
      return id === null ? referenceApi.createBatch(target.value) : referenceApi.updateBatch(id, target.value)
    case 'suppliers':
      return id === null ? referenceApi.createSupplier(target.value) : referenceApi.updateSupplier(id, target.value)
    case 'transport':
      return id === null ? referenceApi.createTransportMode(target.value) : referenceApi.updateTransportMode(id, target.value)
  }
})

const siteForm = computed(() => (editing.value?.kind === 'sites' ? editing.value.value : null))
watch(
  () => siteForm.value?.kind,
  (kind) => {
    const form = siteForm.value
    if (!form) return
    if (kind === 'CLIENT') {
      form.capacity = null
      form.coldStorage = null
      form.clientType ??= 'PHARMACY'
    } else {
      form.clientType = null
      form.coldStorage ??= false
    }
  },
)

const formValid = computed(() => {
  const target = editing.value
  if (!target) return false
  switch (target.kind) {
    case 'sites':
      return !!target.value.name.trim() && target.value.regionId !== null
    case 'products':
    case 'suppliers':
      return !!target.value.name.trim()
    case 'batches':
      return !!target.value.batchNumber.trim() && !!target.value.expiryDate && !!target.value.productId
    case 'transport':
      return true
  }
  return false
})

async function submit() {
  if (!editing.value || !formValid.value) return
  const saved = await save.execute(editing.value)
  if (saved) {
    toast.success(editing.value.id === null ? 'Created.' : 'Saved.')
    editing.value = null
    reference.refresh()
    void run()
  }
}

const titles: Record<Tab, string> = {
  sites: 'site',
  products: 'product',
  batches: 'batch',
  suppliers: 'supplier',
  transport: 'transport mode',
}
const dialogTitle = computed(() => (editing.value ? `${editing.value.id === null ? 'New' : 'Edit'} ${titles[editing.value.kind]}` : ''))

const batchFilter = ref('')
const batches = computed(() => {
  const text = batchFilter.value.trim().toLowerCase()
  const rows = data.value?.batches ?? []
  return text ? rows.filter((batch) => batch.batchNumber.toLowerCase().includes(text) || batch.productName.toLowerCase().includes(text)) : rows
})

const siteColumns: Column[] = [
  { key: 'name', label: 'Name' },
  { key: 'kind', label: 'Kind' },
  { key: 'regionName', label: 'Region', optional: true },
  { key: 'details', label: 'Details', optional: true },
  { key: 'lastSyncAt', label: 'Last sync', optional: true },
  { key: 'active', label: 'Status' },
  { key: 'actions', label: '', align: 'right' },
]
const productColumns: Column[] = [
  { key: 'name', label: 'Name' },
  { key: 'offCode', label: 'Code', optional: true },
  { key: 'temperatureSensitive', label: 'Storage' },
  { key: 'actions', label: '', align: 'right' },
]
const batchColumns: Column[] = [
  { key: 'batchNumber', label: 'Batch' },
  { key: 'productName', label: 'Product' },
  { key: 'expiryDate', label: 'Expiry' },
  { key: 'status', label: 'Status' },
  { key: 'actions', label: '', align: 'right' },
]
const supplierColumns: Column[] = [
  { key: 'name', label: 'Name' },
  { key: 'codeOff', label: 'Code', optional: true },
  { key: 'country', label: 'Country' },
  { key: 'actions', label: '', align: 'right' },
]
const transportColumns: Column[] = [
  { key: 'type', label: 'Mode' },
  { key: 'coldChain', label: 'Cold chain' },
  { key: 'actions', label: '', align: 'right' },
]
</script>

<template>
  <PageHeader title="Reference data" subtitle="Master data used by every other screen.">
    <template #actions>
      <button class="btn btn-primary" type="button" :disabled="!data" @click="openNew"><AppIcon name="plus" :size="16" /> New {{ titles[tab] }}</button>
    </template>
  </PageHeader>

  <div class="tabs" role="tablist">
    <button v-for="item in TABS" :key="item.id" class="tab" role="tab" type="button" :aria-selected="tab === item.id" @click="tab = item.id">
      {{ item.label }}<span v-if="data" class="faint"> · {{ item.id === 'transport' ? data.transportModes.length : data[item.id].length }}</span>
    </button>
  </div>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable v-if="tab === 'sites'" :columns="siteColumns" :rows="data.sites" :row-key="(row) => row.id" :row-class="(row) => (row.active ? undefined : 'row-muted')">
        <template #cell-name="{ row }"><strong>{{ row.name }}</strong><div class="faint">{{ [row.address, row.postCode, row.country].filter(Boolean).join(', ') }}</div></template>
        <template #cell-kind="{ row }"><StatusBadge kind="siteKind" :value="row.kind" /></template>
        <template #cell-details="{ row }">
          <span v-if="row.kind === 'CLIENT'"><StatusBadge kind="clientType" :value="row.clientType" /></span>
          <span v-else>Capacity {{ formatNumber(row.capacity) }}<span v-if="row.coldStorage"> · cold storage</span></span>
        </template>
        <template #cell-lastSyncAt="{ row }"><span class="nowrap">{{ formatDateTime(row.lastSyncAt) }}</span></template>
        <template #cell-active="{ row }"><span :class="row.active ? '' : 'faint'">{{ row.active ? 'Active' : 'Inactive' }}</span></template>
        <template #cell-actions="{ row }"><button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="editSite(row)"><AppIcon name="edit" :size="15" /></button></template>
      </DataTable>

      <DataTable v-else-if="tab === 'products'" :columns="productColumns" :rows="data.products" :row-key="(row) => row.id">
        <template #cell-name="{ row }"><strong>{{ row.name }}</strong></template>
        <template #cell-offCode="{ row }"><code>{{ row.offCode ?? '—' }}</code></template>
        <template #cell-temperatureSensitive="{ row }">
          <span v-if="row.temperatureSensitive" class="row"><AppIcon name="snowflake" :size="14" /> Cold chain (2–8 °C)</span>
          <span v-else class="muted">Room temperature</span>
        </template>
        <template #cell-actions="{ row }"><button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="editProduct(row)"><AppIcon name="edit" :size="15" /></button></template>
      </DataTable>

      <template v-else-if="tab === 'batches'">
        <div class="card-body"><input v-model="batchFilter" class="input" type="search" placeholder="Filter by batch or product" /></div>
        <DataTable :columns="batchColumns" :rows="batches" :row-key="(row) => row.id">
          <template #cell-batchNumber="{ row }"><code>{{ row.batchNumber }}</code></template>
          <template #cell-expiryDate="{ row }">{{ formatDate(row.expiryDate) }}</template>
          <template #cell-status="{ row }"><StatusBadge kind="batchStatus" :value="row.status" /></template>
          <template #cell-actions="{ row }"><button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="editBatch(row)"><AppIcon name="edit" :size="15" /></button></template>
        </DataTable>
      </template>

      <DataTable v-else-if="tab === 'suppliers'" :columns="supplierColumns" :rows="data.suppliers" :row-key="(row) => row.id">
        <template #cell-name="{ row }"><strong>{{ row.name }}</strong></template>
        <template #cell-codeOff="{ row }"><code>{{ row.codeOff ?? '—' }}</code></template>
        <template #cell-country="{ row }">{{ row.country ?? '—' }}</template>
        <template #cell-actions="{ row }"><button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="editSupplier(row)"><AppIcon name="edit" :size="15" /></button></template>
      </DataTable>

      <DataTable v-else :columns="transportColumns" :rows="data.transportModes" :row-key="(row) => row.id">
        <template #cell-type="{ row }"><strong>{{ transportLabel(row.type, false) }}</strong></template>
        <template #cell-coldChain="{ row }">
          <span v-if="row.coldChain" class="row"><AppIcon name="snowflake" :size="14" /> Refrigerated</span>
          <span v-else class="muted">No</span>
        </template>
        <template #cell-actions="{ row }"><button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="editTransport(row)"><AppIcon name="edit" :size="15" /></button></template>
      </DataTable>
    </section>
  </AsyncBlock>

  <ModalDialog v-if="editing && data" :title="dialogTitle" width="600px" @close="editing = null">
    <div v-if="save.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ save.error.value.message }}</p></div>
    <form id="reference-form" class="stack" novalidate @submit.prevent="submit">
      <template v-if="editing.kind === 'sites'">
        <FormField label="Name" required :error="save.error.value?.fieldError('name')"><input v-model="editing.value.name" class="input" maxlength="120" /></FormField>
        <div class="grid-2">
          <FormField label="Kind" required>
            <select v-model="editing.value.kind" class="select" :disabled="editing.id !== null">
              <option v-for="option in enumOptions('siteKind')" :key="option.value" :value="option.value">{{ option.label }}</option>
            </select>
          </FormField>
          <FormField label="Region" required :error="save.error.value?.fieldError('regionId')">
            <select v-model.number="editing.value.regionId" class="select">
              <option v-for="region in data.regions" :key="region.id" :value="region.id">{{ region.name }}</option>
            </select>
          </FormField>
        </div>
        <FormField label="Address"><input v-model="editing.value.address" class="input" maxlength="200" /></FormField>
        <div class="grid-2">
          <FormField label="Post code"><input v-model="editing.value.postCode" class="input" maxlength="12" /></FormField>
          <FormField label="Country"><input v-model="editing.value.country" class="input" maxlength="60" /></FormField>
        </div>
        <FormField v-if="editing.value.kind === 'CLIENT'" label="Client type" required>
          <select v-model="editing.value.clientType" class="select">
            <option v-for="option in enumOptions('clientType')" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
        </FormField>
        <div v-else class="grid-2">
          <FormField label="Capacity (units)"><input v-model.number="editing.value.capacity" class="input" type="number" min="0" /></FormField>
          <FormField label="Cold storage">
            <label class="checkbox"><input v-model="editing.value.coldStorage" type="checkbox" /> Has refrigerated storage</label>
          </FormField>
        </div>
        <label class="checkbox"><input v-model="editing.value.active" type="checkbox" /> Active site</label>
      </template>

      <template v-else-if="editing.kind === 'products'">
        <FormField label="Name" required :error="save.error.value?.fieldError('name')"><input v-model="editing.value.name" class="input" maxlength="120" /></FormField>
        <FormField label="Code"><input v-model="editing.value.offCode" class="input" maxlength="40" /></FormField>
        <label class="checkbox"><input v-model="editing.value.temperatureSensitive" type="checkbox" /> Temperature-sensitive (needs the cold chain)</label>
      </template>

      <template v-else-if="editing.kind === 'batches'">
        <div class="grid-2">
          <FormField label="Batch number" required :error="save.error.value?.fieldError('batchNumber')"><input v-model="editing.value.batchNumber" class="input" maxlength="50" /></FormField>
          <FormField label="Code"><input v-model="editing.value.offCode" class="input" maxlength="40" /></FormField>
        </div>
        <FormField label="Product" required>
          <select v-model.number="editing.value.productId" class="select" :disabled="editing.id !== null">
            <option v-for="product in data.products" :key="product.id" :value="product.id">{{ product.name }}</option>
          </select>
        </FormField>
        <div class="grid-2">
          <FormField label="Expiry date" required :error="save.error.value?.fieldError('expiryDate')"><input v-model="editing.value.expiryDate" class="input" type="date" /></FormField>
          <FormField label="Status" hint="Recalls are managed by the quality team.">
            <select v-model="editing.value.status" class="select" :disabled="editing.value.status === 'RECALLED'">
              <option v-for="option in enumOptions('batchStatus')" :key="option.value" :disabled="option.value === 'RECALLED'" :value="option.value">{{ option.label }}</option>
            </select>
          </FormField>
        </div>
      </template>

      <template v-else-if="editing.kind === 'suppliers'">
        <FormField label="Name" required :error="save.error.value?.fieldError('name')"><input v-model="editing.value.name" class="input" maxlength="120" /></FormField>
        <div class="grid-2">
          <FormField label="Code"><input v-model="editing.value.codeOff" class="input" maxlength="40" /></FormField>
          <FormField label="Country"><input v-model="editing.value.country" class="input" maxlength="60" /></FormField>
        </div>
      </template>

      <template v-else>
        <FormField label="Mode" required>
          <select v-model="editing.value.type" class="select">
            <option v-for="option in enumOptions('transportType')" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
        </FormField>
        <label class="checkbox"><input v-model="editing.value.coldChain" type="checkbox" /> Refrigerated (cold chain)</label>
      </template>
    </form>
    <template #footer>
      <button class="btn" type="button" @click="editing = null">Cancel</button>
      <button class="btn btn-primary" type="submit" form="reference-form" :disabled="save.busy.value || !formValid">{{ save.busy.value ? 'Saving…' : 'Save' }}</button>
    </template>
  </ModalDialog>
</template>
