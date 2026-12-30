<script setup lang="ts">
import { computed, reactive } from 'vue'
import { stockApi } from '@/api/endpoints'
import type { MovementInput, StockLine } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import FormField from '@/components/FormField.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { useAction } from '@/composables/useAsync'
import { useToastStore } from '@/stores/toast'
import { formatNumber } from '@/utils/format'

/** UC03 Manage Stock: record a movement on one stock line (Dev B). */
const props = defineProps<{ line: StockLine }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const toast = useToastStore()

const form = reactive({ type: 'IN' as MovementInput['type'], quantity: null as number | null, reason: '' })
const { busy, error, execute } = useAction((input: MovementInput) => stockApi.addMovement(props.line.stockId, input))

const blocked = computed(() => props.line.status === 'QUARANTINED' || props.line.status === 'EXPIRED')
const delta = computed(() => {
  const quantity = form.quantity ?? 0
  return form.type === 'OUT' ? -quantity : quantity
})
const after = computed(() => props.line.quantity + delta.value)
const localError = computed(() => {
  if (form.quantity === null || Number.isNaN(form.quantity)) return null
  if (!Number.isInteger(form.quantity)) return 'Enter a whole number.'
  if (form.type === 'ADJUSTMENT' ? form.quantity === 0 : form.quantity <= 0) {
    return form.type === 'ADJUSTMENT' ? 'Enter a non-zero number (negative to remove units).' : 'Enter a positive number.'
  }
  if (after.value < props.line.reservedQuantity) return `At most ${formatNumber(props.line.quantity - props.line.reservedQuantity)} unit(s) can be removed (the rest is reserved).`
  return null
})

async function submit() {
  if (form.quantity === null || localError.value) return
  const saved = await execute({ type: form.type, quantity: form.quantity, reason: form.reason.trim() || null })
  if (saved) {
    toast.success(`Movement recorded on ${props.line.batchNumber}.`)
    emit('saved')
  }
}
</script>

<template>
  <ModalDialog :title="`Stock movement · ${line.batchNumber}`" @close="emit('close')">
    <p class="muted">{{ line.productName }} at {{ line.siteName }} — on hand {{ formatNumber(line.quantity) }}, reserved {{ formatNumber(line.reservedQuantity) }}.</p>

    <div v-if="blocked && form.type === 'OUT'" class="banner banner-danger">
      <AppIcon name="ban" />
      <p>This batch is {{ line.status === 'EXPIRED' ? 'expired' : 'blocked by quality' }}: it cannot leave the stock. Use an adjustment to destroy it.</p>
    </div>
    <div v-if="error" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ error.message }}</p></div>

    <form id="movement-form" class="stack" novalidate @submit.prevent="submit">
      <FormField label="Type" required>
        <div class="row">
          <label class="checkbox"><input v-model="form.type" type="radio" value="IN" /> Reception (in)</label>
          <label class="checkbox"><input v-model="form.type" type="radio" value="OUT" /> Dispensing (out)</label>
          <label class="checkbox"><input v-model="form.type" type="radio" value="ADJUSTMENT" /> Adjustment</label>
        </div>
      </FormField>
      <FormField
        label="Quantity"
        required
        :error="localError ?? error?.fieldError('quantity')"
        :hint="form.type === 'ADJUSTMENT' ? 'Negative to remove units (breakage, destruction, inventory gap).' : undefined"
      >
        <input v-model.number="form.quantity" class="input" type="number" step="1" :min="form.type === 'ADJUSTMENT' ? undefined : 1" :aria-invalid="!!localError" />
      </FormField>
      <FormField label="Reason" :required="form.type === 'ADJUSTMENT'" :error="error?.fieldError('reason')">
        <textarea v-model="form.reason" class="textarea" maxlength="255" placeholder="e.g. delivery note 4521, destruction of expired units…" />
      </FormField>
      <p v-if="form.quantity" class="muted">On hand after the movement: <strong>{{ formatNumber(after) }}</strong></p>
    </form>

    <template #footer>
      <button class="btn" type="button" @click="emit('close')">Cancel</button>
      <button
        class="btn btn-primary"
        type="submit"
        form="movement-form"
        :disabled="busy || form.quantity === null || !!localError || (form.type === 'ADJUSTMENT' && !form.reason.trim())"
      >
        {{ busy ? 'Saving…' : 'Record movement' }}
      </button>
    </template>
  </ModalDialog>
</template>
