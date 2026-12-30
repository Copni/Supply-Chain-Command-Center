<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { shipmentsApi } from '@/api/endpoints'
import type { ShipmentInput, TransportOption } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import type { Column } from '@/components/table'
import { transportLabel } from '@/config/labels'
import { useAction, useAsync } from '@/composables/useAsync'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatHours, formatMoney, formatNumber, todayIso } from '@/utils/format'

/**
 * UC07 Manage Shipment (Dev C): the backend proposes a FEFO allocation and
 * scores the transport modes (cold chain first, then delay, then cost).
 * Nothing is saved until the planner confirms.
 */
const props = defineProps<{ orderId: number }>()
const router = useRouter()
const toast = useToastStore()

const { data, error, loading, run } = useAsync(() => shipmentsApi.proposal(props.orderId))
const selected = ref<number | null>(null)
const departureDate = ref(todayIso())
const create = useAction((input: ShipmentInput) => shipmentsApi.create(input))

watch(data, (proposal) => {
  selected.value = proposal?.recommendedTransportModeId ?? null
})

const choice = computed<TransportOption | undefined>(() => data.value?.options.find((option) => option.transportModeId === selected.value))
const canConfirm = computed(
  () => !!data.value && !!choice.value && choice.value.coldChainOK && data.value.allocations.length > 0 && data.value.originSiteId !== null,
)

async function confirm() {
  if (!canConfirm.value || selected.value === null) return
  const created = await create.execute({ orderId: props.orderId, transportModeId: selected.value, departureDate: departureDate.value })
  if (created) {
    toast.success(`Shipment ${created.number} planned.`)
    await router.push(`/shipments/${created.id}`)
  }
}

const allocationColumns: Column[] = [
  { key: 'productName', label: 'Product' },
  { key: 'batchNumber', label: 'Batch' },
  { key: 'expiryDate', label: 'Expiry' },
  { key: 'quantity', label: 'Quantity', align: 'right' },
]
</script>

<template>
  <PageHeader
    title="Plan shipment"
    :subtitle="data ? `Order ${data.orderNumber} → ${data.destinationSiteName}` : undefined"
    :back="`/orders/${orderId}`"
  />

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <div v-if="create.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ create.error.value.message }}</p></div>
      <div v-for="warning in data.warnings" :key="warning" class="banner banner-warning"><AppIcon name="alert" /><p>{{ warning }}</p></div>
      <div v-if="data.originSiteId === null" class="banner banner-danger">
        <AppIcon name="ban" /><p>No distribution center can serve this order: the shipment cannot be planned.</p>
      </div>

      <section class="card card-body stack">
        <div class="row">
          <h2>Recommendation</h2>
          <span v-if="data.requiresColdChain" class="row muted"><AppIcon name="snowflake" :size="14" /> Cold chain required</span>
        </div>
        <p class="muted">{{ data.explanation }}</p>
        <div class="options" role="radiogroup" aria-label="Transport mode">
          <label
            v-for="option in data.options"
            :key="option.transportModeId"
            class="option card"
            :class="{ selected: selected === option.transportModeId, refused: !option.coldChainOK }"
          >
            <input v-model="selected" type="radio" :value="option.transportModeId" :disabled="!option.coldChainOK" />
            <div class="option-body">
              <div class="row">
                <strong>{{ transportLabel(option.transportType, option.coldChain) }}</strong>
                <span v-if="option.recommended" class="pill">Recommended</span>
                <span v-if="!option.coldChainOK" class="pill pill-danger">No cold chain</span>
              </div>
              <div class="figures">
                <span><AppIcon name="clock" :size="14" /> {{ formatHours(option.estimatedDelayHours) }}</span>
                <span>{{ formatMoney(option.estimatedCost) }}</span>
              </div>
              <p class="faint">{{ option.explanation }}</p>
            </div>
          </label>
        </div>
      </section>

      <div class="grid-2">
        <section class="card">
          <div class="card-header">
            <h2>FEFO allocation</h2>
            <span class="faint">· from {{ data.originSiteName ?? '—' }}</span>
          </div>
          <DataTable :columns="allocationColumns" :rows="data.allocations" :row-key="(row) => `${row.productId}-${row.batchId}`" empty-title="No stock can be allocated">
            <template #cell-batchNumber="{ row }"><code>{{ row.batchNumber }}</code></template>
            <template #cell-expiryDate="{ row }"><span class="nowrap">{{ formatDate(row.expiryDate) }}</span></template>
            <template #cell-quantity="{ row }">{{ formatNumber(row.quantity) }}</template>
          </DataTable>
        </section>
        <section class="card card-body stack">
          <h2>Confirm</h2>
          <FormField label="Departure date" required :error="create.error.value?.fieldError('departureDate')">
            <input v-model="departureDate" class="input" type="date" :min="todayIso()" />
          </FormField>
          <dl v-if="choice" class="dl">
            <dt>Transport</dt>
            <dd>{{ transportLabel(choice.transportType, choice.coldChain) }}</dd>
            <dt>Estimated delay</dt>
            <dd>{{ formatHours(choice.estimatedDelayHours) }}</dd>
            <dt>Estimated cost</dt>
            <dd>{{ formatMoney(choice.estimatedCost) }}</dd>
          </dl>
          <p class="faint">Confirming reserves the allocated quantities at the distribution center.</p>
          <button class="btn btn-primary" type="button" :disabled="!canConfirm || create.busy.value" @click="confirm">
            {{ create.busy.value ? 'Planning…' : 'Plan this shipment' }}
          </button>
        </section>
      </div>
    </template>
  </AsyncBlock>
</template>

<style scoped>
.options {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}
.option {
  display: flex;
  gap: 10px;
  padding: 14px;
  cursor: pointer;
  box-shadow: none;
}
.option input {
  margin-top: 3px;
  accent-color: var(--primary);
}
.option.selected {
  border-color: var(--primary);
  background: var(--primary-soft);
}
.option.refused {
  cursor: not-allowed;
  opacity: 0.6;
}
.option-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}
.figures {
  display: flex;
  gap: 14px;
  font-variant-numeric: tabular-nums;
}
.figures span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.pill {
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 11px;
  font-weight: 650;
}
.pill-danger {
  background: var(--danger-soft);
  color: var(--danger);
}
</style>
