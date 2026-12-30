<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ordersApi } from '@/api/endpoints'
import type { OrderInput, OrderType, Product, Site, Supplier } from '@/api/types'
import { ApiError, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import { enumOptions } from '@/config/labels'
import { useAction } from '@/composables/useAsync'
import { useReferenceStore } from '@/stores/reference'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { todayIso } from '@/utils/format'

/** Manual order creation, "CMD" (Dev B). */
const router = useRouter()
const reference = useReferenceStore()
const session = useSessionStore()
const toast = useToastStore()

const sites = ref<Site[]>([])
const products = ref<Product[]>([])
const suppliers = ref<Supplier[]>([])
const loadError = ref<ApiError | null>(null)
const loading = ref(true)

interface LineForm {
  key: number
  productId: number | null
  quantity: number | null
  unitPrice: number | null
}
let nextKey = 1
const form = reactive({
  type: 'RESTOCK' as OrderType,
  destinationSiteId: null as number | null,
  wantedDate: todayIso(7),
  supplierIds: [] as number[],
  lines: [{ key: nextKey++, productId: null, quantity: null, unitPrice: null }] as LineForm[],
})

const { busy, error, execute } = useAction((input: OrderInput) => ordersApi.create(input))

async function load() {
  loading.value = true
  loadError.value = null
  try {
    const [allSites, allProducts, allSuppliers] = await Promise.all([
      reference.loadSites(),
      reference.loadProducts(),
      reference.loadSuppliers(),
    ])
    // A regional planner orders only for the sites of their region.
    sites.value = allSites.filter((site) => site.active && (session.role !== 'REGIONAL_PLANNER' || site.regionId === session.me?.regionId))
    products.value = allProducts
    suppliers.value = allSuppliers
  } catch (caught) {
    loadError.value = toApiError(caught)
  } finally {
    loading.value = false
  }
}
onMounted(load)

function addLine() {
  form.lines.push({ key: nextKey++, productId: null, quantity: null, unitPrice: null })
}
function removeLine(key: number) {
  form.lines = form.lines.filter((line) => line.key !== key)
}

const coldChain = computed(() =>
  form.lines.some((line) => products.value.find((product) => product.id === line.productId)?.temperatureSensitive),
)
const duplicate = computed(() => {
  const ids = form.lines.map((line) => line.productId).filter((id) => id !== null)
  return new Set(ids).size !== ids.length
})
const pastDate = computed(() => !!form.wantedDate && form.wantedDate < todayIso())
const valid = computed(
  () =>
    form.destinationSiteId !== null &&
    form.lines.length > 0 &&
    form.lines.every((line) => line.productId !== null && Number.isInteger(line.quantity) && (line.quantity ?? 0) > 0) &&
    !duplicate.value &&
    !pastDate.value,
)

function lineError(index: number, field: string) {
  return error.value?.fieldError(`lines[${index}].${field}`)
}

async function submit() {
  if (!valid.value) return
  const created = await execute({
    type: form.type,
    destinationSiteId: form.destinationSiteId as number,
    wantedDate: form.wantedDate || null,
    supplierIds: form.supplierIds,
    lines: form.lines.map((line) => ({ productId: line.productId as number, quantity: line.quantity as number, unitPrice: line.unitPrice || null })),
  })
  if (created) {
    toast.success(`Order ${created.number} created.`)
    await router.push(`/orders/${created.id}`)
  }
}
</script>

<template>
  <PageHeader title="New order" subtitle="Create a manual order for a site." back="/orders" />

  <AsyncBlock :loading="loading" :error="loadError" @retry="load">
    <form class="stack" novalidate @submit.prevent="submit">
      <div v-if="error" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ error.message }}</p></div>

      <section class="card card-body stack">
        <h2>Order</h2>
        <div class="grid-3">
          <FormField label="Type" required>
            <select v-model="form.type" class="select">
              <option v-for="option in enumOptions('orderType')" :key="option.value" :value="option.value">{{ option.label }}</option>
            </select>
          </FormField>
          <FormField label="Destination site" required :error="error?.fieldError('destinationSiteId')">
            <select v-model.number="form.destinationSiteId" class="select">
              <option :value="null" disabled>Choose a site</option>
              <option v-for="site in sites" :key="site.id" :value="site.id">{{ site.name }}</option>
            </select>
          </FormField>
          <FormField label="Wanted by" :error="pastDate ? 'The date cannot be in the past.' : error?.fieldError('wantedDate')">
            <input v-model="form.wantedDate" class="input" type="date" :min="todayIso()" :aria-invalid="pastDate" />
          </FormField>
        </div>
        <FormField label="Suppliers" hint="Optional. Hold Ctrl (or Cmd) to select several.">
          <select v-model="form.supplierIds" class="select multi" multiple>
            <option v-for="supplier in suppliers" :key="supplier.id" :value="supplier.id">{{ supplier.name }}</option>
          </select>
        </FormField>
      </section>

      <section class="card card-body stack">
        <div class="row">
          <h2>Products</h2>
          <span class="spacer" />
          <span v-if="coldChain" class="row muted"><AppIcon name="snowflake" :size="14" /> Cold chain required</span>
        </div>
        <p v-if="error?.fieldError('lines')" class="field-error">{{ error.fieldError('lines') }}</p>
        <div v-for="(line, index) in form.lines" :key="line.key" class="line">
          <FormField label="Product" required :error="lineError(index, 'productId')">
            <select v-model.number="line.productId" class="select">
              <option :value="null" disabled>Choose a product</option>
              <option v-for="product in products" :key="product.id" :value="product.id">
                {{ product.name }}{{ product.temperatureSensitive ? ' ❄' : '' }}
              </option>
            </select>
          </FormField>
          <FormField label="Quantity" required :error="lineError(index, 'quantity')">
            <input v-model.number="line.quantity" class="input" type="number" min="1" step="1" />
          </FormField>
          <FormField label="Unit price (€)">
            <input v-model.number="line.unitPrice" class="input" type="number" min="0" step="0.01" />
          </FormField>
          <button class="btn btn-ghost btn-icon remove" type="button" aria-label="Remove line" :disabled="form.lines.length === 1" @click="removeLine(line.key)">
            <AppIcon name="close" />
          </button>
        </div>
        <p v-if="duplicate" class="banner banner-warning"><AppIcon name="alert" /> Each product can appear only once: merge the quantities.</p>
        <div><button class="btn" type="button" @click="addLine"><AppIcon name="plus" :size="16" /> Add a product</button></div>
      </section>

      <div class="row">
        <span class="spacer" />
        <RouterLink to="/orders" class="btn">Cancel</RouterLink>
        <button class="btn btn-primary" type="submit" :disabled="busy || !valid">{{ busy ? 'Creating…' : 'Create order' }}</button>
      </div>
    </form>
  </AsyncBlock>
</template>

<style scoped>
.line {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(0, 1fr) minmax(0, 1fr) auto;
  gap: 12px;
  align-items: end;
}
.multi {
  height: auto;
  min-height: 90px;
  padding: 6px;
}
.field-error {
  color: var(--danger);
  font-size: 13px;
}
@media (max-width: 720px) {
  .line {
    grid-template-columns: 1fr 1fr;
  }
  .line > :first-child {
    grid-column: 1 / -1;
  }
}
</style>
