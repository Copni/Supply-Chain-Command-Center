<script setup lang="ts">
import { computed } from 'vue'
import { recallsApi } from '@/api/endpoints'
import type { RecallStatus } from '@/api/types'
import AppIcon from '@/components/AppIcon.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import { useAction, useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'
import TraceSites from './TraceSites.vue'

const props = defineProps<{ id: number }>()
const session = useSessionStore()
const toast = useToastStore()
const canManage = computed(() => session.role === 'QUALITY')

const { data, error, loading, run } = useAsync(() => recallsApi.get(props.id))
const change = useAction((status: RecallStatus) => recallsApi.setStatus(props.id, status))

async function setStatus(status: RecallStatus) {
  const question = status === 'COMPLETED' ? 'Close this recall as completed?' : 'Cancel this recall? The batch goes back to quarantine.'
  if (!window.confirm(question)) return
  const saved = await change.execute(status)
  if (saved) {
    data.value = saved
    toast.success(`Recall ${status === 'COMPLETED' ? 'completed' : 'cancelled'}.`)
  } else if (change.error.value) {
    toast.error(change.error.value.message)
  }
}
</script>

<template>
  <PageHeader :title="data ? `Recall of ${data.batchNumber}` : 'Recall'" back="/recalls">
    <template v-if="data" #subtitle><StatusBadge kind="recallStatus" :value="data.status" /> · {{ data.productName }}</template>
    <template v-if="data && canManage && data.status === 'ACTIVE'" #actions>
      <button class="btn btn-primary" type="button" :disabled="change.busy.value" @click="setStatus('COMPLETED')"><AppIcon name="check" :size="16" /> Mark completed</button>
      <button class="btn" type="button" :disabled="change.busy.value" @click="setStatus('CANCELLED')">Cancel recall</button>
    </template>
  </PageHeader>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <template v-if="data">
      <section class="card card-body">
        <dl class="dl">
          <dt>Triggered</dt>
          <dd>{{ formatDateTime(data.date) }} by {{ data.triggeredByName }}</dd>
          <dt>Reason</dt>
          <dd>{{ data.reason }}</dd>
          <dt>Alerts sent</dt>
          <dd>{{ data.alertCount }}</dd>
        </dl>
      </section>
      <section class="card">
        <div class="card-header"><h2>Affected sites</h2><span class="faint">· {{ data.affectedSiteCount }}</span></div>
        <TraceSites :sites="data.affectedSites" empty-title="No site held this batch" />
      </section>
    </template>
  </AsyncBlock>
</template>
