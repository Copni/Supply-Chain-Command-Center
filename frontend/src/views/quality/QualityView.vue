<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { qualityApi, referenceApi } from '@/api/endpoints'
import type { Batch, QualityBatch, QualityDecisionInput } from '@/api/types'
import { toApiError } from '@/api/http'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import ModalDialog from '@/components/ModalDialog.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions } from '@/config/labels'
import { useAction, useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime, formatNumber } from '@/utils/format'

/** UC12 Handle Quality Issue (Dev D): quarantine, monitor or release a batch. */
const session = useSessionStore()
const toast = useToastStore()
const canDecide = computed(() => session.role === 'QUALITY')

const { data, error, loading, run } = useAsync(() => qualityApi.watchedBatches())

interface Target {
  batchId: number
  batchNumber: string
  productName: string
  status: QualityBatch['status']
}
const target = ref<Target | null>(null)
const pickingBatch = ref(false)
const allBatches = ref<Batch[]>([])
const pickedBatchId = ref<number | null>(null)
const pickError = ref<string | null>(null)

const form = reactive<QualityDecisionInput>({ issueType: 'TEMPERATURE', severity: 'MEDIUM', decision: 'QUARANTINE', comment: '' })
const decide = useAction((batchId: number, input: QualityDecisionInput) => qualityApi.decide(batchId, input))

function open(row: Target) {
  target.value = row
  form.issueType = 'TEMPERATURE'
  form.severity = 'MEDIUM'
  form.decision = row.status === 'QUARANTINE' ? 'RELEASE' : 'QUARANTINE'
  form.comment = ''
  decide.reset()
}

async function openPicker() {
  pickingBatch.value = true
  pickedBatchId.value = null
  pickError.value = null
  try {
    allBatches.value = (await referenceApi.batches()).filter((batch) => batch.status !== 'RECALLED')
  } catch (caught) {
    pickError.value = toApiError(caught).message
  }
}
function pick() {
  const batch = allBatches.value.find((item) => item.id === pickedBatchId.value)
  if (!batch) return
  pickingBatch.value = false
  open({ batchId: batch.id, batchNumber: batch.batchNumber, productName: batch.productName, status: batch.status })
}

const releaseInvalid = computed(() => form.decision === 'RELEASE' && target.value?.status !== 'QUARANTINE')

async function submit() {
  if (!target.value || !form.comment.trim() || releaseInvalid.value) return
  const saved = await decide.execute(target.value.batchId, { ...form, comment: form.comment.trim() })
  if (saved) {
    toast.success(`Decision recorded for ${saved.batchNumber}.`)
    target.value = null
    void run()
  }
}

const columns: Column[] = [
  { key: 'batchNumber', label: 'Batch' },
  { key: 'productName', label: 'Product' },
  { key: 'expiryDate', label: 'Expiry', optional: true },
  { key: 'status', label: 'Batch status' },
  { key: 'totalQuantity', label: 'Units on sites', align: 'right', optional: true },
  { key: 'lastDecision', label: 'Last decision' },
  { key: 'actions', label: '', align: 'right' },
]
</script>

<template>
  <PageHeader title="Quality issues" subtitle="Batches under quarantine or monitoring, and the decisions taken.">
    <template v-if="canDecide" #actions>
      <button class="btn btn-primary" type="button" @click="openPicker"><AppIcon name="plus" :size="16" /> Report an issue</button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable :columns="columns" :rows="data" :row-key="(row) => row.batchId" empty-title="No batch under watch" empty-message="Use “Report an issue” to quarantine or monitor a batch.">
        <template #cell-batchNumber="{ row }">
          <RouterLink :to="{ path: '/traceability', query: { number: row.batchNumber } }"><code>{{ row.batchNumber }}</code></RouterLink>
        </template>
        <template #cell-expiryDate="{ row }">{{ formatDate(row.expiryDate) }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="batchStatus" :value="row.status" /></template>
        <template #cell-totalQuantity="{ row }">{{ formatNumber(row.totalQuantity) }} <span class="faint">({{ row.siteCount }} site(s))</span></template>
        <template #cell-lastDecision="{ row }">
          <StatusBadge v-if="row.lastDecision" kind="qualityDecision" :value="row.lastDecision" />
          <span v-else class="faint">—</span>
          <div v-if="row.lastDecisionAt" class="faint">{{ formatDateTime(row.lastDecisionAt) }}</div>
          <div v-if="row.lastComment" class="muted comment">{{ row.lastComment }}</div>
        </template>
        <template #cell-actions="{ row }">
          <button v-if="canDecide && row.status !== 'RECALLED'" class="btn btn-sm" type="button" @click="open(row)">Decide</button>
        </template>
      </DataTable>
    </section>
  </AsyncBlock>

  <ModalDialog v-if="pickingBatch" title="Report a quality issue" @close="pickingBatch = false">
    <div v-if="pickError" class="banner banner-danger"><AppIcon name="alert" /><p>{{ pickError }}</p></div>
    <FormField label="Batch concerned" required>
      <select v-model.number="pickedBatchId" class="select">
        <option :value="null" disabled>Choose a batch</option>
        <option v-for="batch in allBatches" :key="batch.id" :value="batch.id">{{ batch.batchNumber }} — {{ batch.productName }}</option>
      </select>
    </FormField>
    <template #footer>
      <button class="btn" type="button" @click="pickingBatch = false">Cancel</button>
      <button class="btn btn-primary" type="button" :disabled="pickedBatchId === null" @click="pick">Continue</button>
    </template>
  </ModalDialog>

  <ModalDialog v-if="target" :title="`Quality decision · ${target.batchNumber}`" @close="target = null">
    <p class="muted">{{ target.productName }} — currently <StatusBadge kind="batchStatus" :value="target.status" /></p>
    <div v-if="decide.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ decide.error.value.message }}</p></div>
    <form id="quality-form" class="stack" novalidate @submit.prevent="submit">
      <div class="grid-2">
        <FormField label="Issue type" required>
          <select v-model="form.issueType" class="select">
            <option v-for="option in enumOptions('qualityIssueType')" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
        </FormField>
        <FormField label="Severity" required>
          <select v-model="form.severity" class="select">
            <option v-for="option in enumOptions('severity')" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
        </FormField>
      </div>
      <FormField label="Decision" required :error="releaseInvalid ? 'Only a batch in quarantine can be released.' : undefined">
        <div class="row">
          <label v-for="option in enumOptions('qualityDecision')" :key="option.value" class="checkbox">
            <input v-model="form.decision" type="radio" :value="option.value" /> {{ option.label }}
          </label>
        </div>
      </FormField>
      <p v-if="form.decision === 'QUARANTINE'" class="banner banner-warning">
        <AppIcon name="ban" /> The batch will be blocked on every site: it can no longer be dispensed or shipped.
      </p>
      <FormField label="Comment" required :error="decide.error.value?.fieldError('comment')">
        <textarea v-model="form.comment" class="textarea" maxlength="500" placeholder="What was observed, and why this decision" />
      </FormField>
    </form>
    <template #footer>
      <button class="btn" type="button" @click="target = null">Cancel</button>
      <button class="btn btn-primary" type="submit" form="quality-form" :disabled="decide.busy.value || !form.comment.trim() || releaseInvalid">
        {{ decide.busy.value ? 'Saving…' : 'Record decision' }}
      </button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.comment {
  max-width: 320px;
  font-size: 12px;
}
</style>
