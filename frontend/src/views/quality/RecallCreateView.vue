<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { recallsApi, referenceApi, traceApi } from '@/api/endpoints'
import type { Batch, BatchTrace, RecallInput } from '@/api/types'
import { ApiError, toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import FormField from '@/components/FormField.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import { useAction } from '@/composables/useAsync'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatNumber } from '@/utils/format'
import TraceSites from './TraceSites.vue'

/**
 * UC11 (Dev D): choose the batch, preview the affected sites, confirm.
 * The backend blocks the batch, creates the recall and alerts every affected site.
 */
const route = useRoute()
const router = useRouter()
const toast = useToastStore()

const batches = ref<Batch[]>([])
const loadError = ref<ApiError | null>(null)
const loading = ref(true)
const batchId = ref<number | null>(Number(route.query.batchId) || null)
const reason = ref('')
const preview = ref<BatchTrace | null>(null)
const previewError = ref<string | null>(null)
const confirming = ref(false)
const create = useAction((input: RecallInput) => recallsApi.create(input))

async function load() {
  loading.value = true
  loadError.value = null
  try {
    batches.value = (await referenceApi.batches()).filter((batch) => batch.status !== 'RECALLED')
  } catch (caught) {
    loadError.value = toApiError(caught)
  } finally {
    loading.value = false
  }
}
onMounted(load)

const batch = computed(() => batches.value.find((item) => item.id === batchId.value))
watch(
  batch,
  async (value) => {
    preview.value = null
    previewError.value = null
    if (!value) return
    try {
      preview.value = await traceApi.trace(value.batchNumber)
    } catch (caught) {
      previewError.value = toApiError(caught).message
    }
  },
  { immediate: true },
)

const affected = computed(() => preview.value?.sites.filter((site) => site.currentQuantity > 0) ?? [])
const reasonError = computed(() => (reason.value && reason.value.trim().length < 10 ? 'Describe the reason in at least 10 characters.' : null))
const valid = computed(() => !!batch.value && reason.value.trim().length >= 10)

async function submit() {
  if (!batch.value) return
  const created = await create.execute({ batchId: batch.value.id, reason: reason.value.trim() })
  confirming.value = false
  if (created) {
    toast.success(`Recall of ${created.batchNumber} triggered: ${created.affectedSiteCount} site(s) alerted.`)
    await router.push(`/recalls/${created.id}`)
  }
}
</script>

<template>
  <PageHeader title="Trigger a recall" subtitle="Withdraw a batch from the whole network." back="/recalls" />

  <AsyncBlock :loading="loading" :error="loadError" @retry="load">
    <div v-if="create.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ create.error.value.message }}</p></div>

    <section class="card card-body stack">
      <FormField label="Batch" required :error="create.error.value?.fieldError('batchId')">
        <select v-model.number="batchId" class="select">
          <option :value="null" disabled>Choose the batch to recall</option>
          <option v-for="item in batches" :key="item.id" :value="item.id">{{ item.batchNumber }} — {{ item.productName }}</option>
        </select>
      </FormField>
      <FormField label="Reason" required :error="reasonError ?? create.error.value?.fieldError('reason')">
        <textarea v-model="reason" class="textarea" maxlength="500" placeholder="e.g. contamination found by the manufacturer, see notice 2027-014" />
      </FormField>
    </section>

    <section v-if="batch" class="card">
      <div class="card-header">
        <h2>Impact preview</h2>
        <code>{{ batch.batchNumber }}</code>
        <StatusBadge kind="batchStatus" :value="batch.status" />
        <span class="faint">exp. {{ formatDate(batch.expiryDate) }}</span>
      </div>
      <div v-if="previewError" class="card-body banner banner-danger"><AppIcon name="alert" /><p>{{ previewError }}</p></div>
      <template v-else-if="preview">
        <div class="card-body">
          <p>
            <strong>{{ affected.length }}</strong> site(s) still hold
            <strong>{{ formatNumber(affected.reduce((sum, site) => sum + site.currentQuantity, 0)) }}</strong> unit(s) and will be alerted.
          </p>
        </div>
        <TraceSites :sites="preview.sites" empty-title="No site received this batch" />
      </template>
    </section>

    <div class="row">
      <span class="spacer" />
      <RouterLink to="/recalls" class="btn">Cancel</RouterLink>
      <button class="btn btn-danger" type="button" :disabled="!valid || create.busy.value" @click="confirming = true">
        <AppIcon name="siren" :size="16" /> Trigger recall
      </button>
    </div>
  </AsyncBlock>

  <ModalDialog v-if="confirming && batch" title="Confirm the recall" @close="confirming = false">
    <p>
      Batch <strong>{{ batch.batchNumber }}</strong> ({{ batch.productName }}) will be blocked on every site and
      {{ affected.length }} site(s) will receive an alert. This action is recorded in the audit trail.
    </p>
    <template #footer>
      <button class="btn" type="button" @click="confirming = false">Back</button>
      <button class="btn btn-danger" type="button" :disabled="create.busy.value" @click="submit">{{ create.busy.value ? 'Triggering…' : 'Confirm recall' }}</button>
    </template>
  </ModalDialog>
</template>
