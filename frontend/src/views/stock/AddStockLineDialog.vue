<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { referenceApi, stockApi } from '@/api/endpoints'
import type { Batch, NewStockLineInput } from '@/api/types'
import { toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import FormField from '@/components/FormField.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import { useAction } from '@/composables/useAsync'
import { useToastStore } from '@/stores/toast'
import { formatDate } from '@/utils/format'

/** UC03: receive a batch that the site does not hold yet (creates the stock line). */
const props = defineProps<{ siteId: number }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const toast = useToastStore()

const batches = ref<Batch[]>([])
const loadError = ref<string | null>(null)
const form = reactive({ batchId: null as number | null, quantity: null as number | null, threshold: null as number | null, reason: '' })
const { busy, error, execute } = useAction((input: NewStockLineInput) => stockApi.addLine(props.siteId, input))

onMounted(async () => {
  try {
    batches.value = (await referenceApi.batches({ status: 'AVAILABLE' })).sort((a, b) => (a.expiryDate ?? '9999').localeCompare(b.expiryDate ?? '9999'))
  } catch (caught) {
    loadError.value = toApiError(caught).message
  }
})

const valid = computed(() => form.batchId !== null && Number.isInteger(form.quantity) && (form.quantity ?? 0) > 0)

async function submit() {
  if (!valid.value) return
  const saved = await execute({
    batchId: form.batchId as number,
    quantity: form.quantity as number,
    threshold: form.threshold || null,
    reason: form.reason.trim() || null,
  })
  if (saved) {
    toast.success(`Batch ${saved.batchNumber} received.`)
    emit('saved')
  }
}
</script>

<template>
  <ModalDialog title="Receive a new batch" @close="emit('close')">
    <div v-if="loadError" class="banner banner-danger"><AppIcon name="alert" /><p>{{ loadError }}</p></div>
    <div v-if="error" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ error.message }}</p></div>
    <form id="add-line-form" class="stack" novalidate @submit.prevent="submit">
      <FormField label="Batch" required :error="error?.fieldError('batchId')">
        <select v-model.number="form.batchId" class="select">
          <option :value="null" disabled>Choose a batch</option>
          <option v-for="batch in batches" :key="batch.id" :value="batch.id">
            {{ batch.batchNumber }} — {{ batch.productName }} (exp. {{ formatDate(batch.expiryDate) }})
          </option>
        </select>
      </FormField>
      <div class="grid-2">
        <FormField label="Quantity received" required :error="error?.fieldError('quantity')">
          <input v-model.number="form.quantity" class="input" type="number" min="1" step="1" />
        </FormField>
        <FormField label="Alert threshold" hint="Optional: low-stock level for this line.">
          <input v-model.number="form.threshold" class="input" type="number" min="0" step="1" />
        </FormField>
      </div>
      <FormField label="Reason">
        <input v-model="form.reason" class="input" maxlength="255" placeholder="e.g. delivery note number" />
      </FormField>
    </form>
    <template #footer>
      <button class="btn" type="button" @click="emit('close')">Cancel</button>
      <button class="btn btn-primary" type="submit" form="add-line-form" :disabled="busy || !valid">{{ busy ? 'Saving…' : 'Receive' }}</button>
    </template>
  </ModalDialog>
</template>
