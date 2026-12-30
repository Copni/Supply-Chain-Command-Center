<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { alertsApi } from '@/api/endpoints'
import type { Alert, AlertStatus, AlertType } from '@/api/types'
import AsyncBlock from '@/components/AsyncBlock.vue'
import DataTable from '@/components/DataTable.vue'
import FormField from '@/components/FormField.vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusBadge from '@/components/StatusBadge.vue'
import type { Column } from '@/components/table'
import { enumOptions } from '@/config/labels'
import { useAsync } from '@/composables/useAsync'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'
import { toApiError } from '@/api/http'

/** UC05 Manage Alerts, reduced (Dev D): see my alerts, acknowledge, resolve or dismiss them. */
const session = useSessionStore()
const toast = useToastStore()
const isAdmin = computed(() => session.role === 'ADMIN')

const scope = ref<'mine' | 'all'>('mine')
const status = ref<'' | AlertStatus>('OPEN')
const type = ref<'' | AlertType>('')
const busyId = ref<number | null>(null)

const { data, error, loading, run } = useAsync(() =>
  alertsApi.list({ scope: scope.value, status: status.value || undefined, type: type.value || undefined }),
)
watch([scope, status, type], () => void run())

async function setStatus(alert: Alert, next: AlertStatus) {
  busyId.value = alert.id
  try {
    await alertsApi.setStatus(alert.id, next)
    await run()
  } catch (caught) {
    toast.error(toApiError(caught).message)
  } finally {
    busyId.value = null
  }
}

function link(alert: Alert): string | null {
  if (alert.recallId) return `/recalls/${alert.recallId}`
  if (alert.shipmentId) return `/shipments/${alert.shipmentId}`
  if (alert.stockId) return `/stock/${alert.stockId}/movements`
  return null
}

const columns: Column[] = [
  { key: 'date', label: 'Date' },
  { key: 'type', label: 'Type' },
  { key: 'message', label: 'Message' },
  { key: 'siteName', label: 'Site', optional: true },
  { key: 'status', label: 'Status' },
  { key: 'actions', label: '', align: 'right' },
]
</script>

<template>
  <PageHeader title="Alerts" subtitle="Stock, expiry, delay, quality and recall alerts addressed to you." />

  <section class="card card-body filters">
    <FormField v-if="isAdmin" label="Scope">
      <select v-model="scope" class="select">
        <option value="mine">My alerts</option>
        <option value="all">All alerts</option>
      </select>
    </FormField>
    <FormField label="Status">
      <select v-model="status" class="select">
        <option value="">All statuses</option>
        <option v-for="option in enumOptions('alertStatus')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
    <FormField label="Type">
      <select v-model="type" class="select">
        <option value="">All types</option>
        <option v-for="option in enumOptions('alertType')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
  </section>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable
        :columns="columns"
        :rows="data"
        :row-key="(row) => row.id"
        :row-class="(row) => (row.status === 'OPEN' ? 'row-danger' : row.status === 'ACKNOWLEDGED' ? 'row-warning' : 'row-muted')"
        empty-title="No alert"
        :empty-message="status === 'OPEN' ? 'Nothing needs your attention right now.' : undefined"
      >
        <template #cell-date="{ row }"><span class="nowrap">{{ formatDateTime(row.date) }}</span></template>
        <template #cell-type="{ row }"><StatusBadge kind="alertType" :value="row.type" /></template>
        <template #cell-message="{ row }">
          <RouterLink v-if="link(row)" :to="link(row)!">{{ row.message }}</RouterLink>
          <span v-else>{{ row.message }}</span>
        </template>
        <template #cell-siteName="{ row }">{{ row.siteName ?? '—' }}</template>
        <template #cell-status="{ row }"><StatusBadge kind="alertStatus" :value="row.status" /></template>
        <template #cell-actions="{ row }">
          <div class="row actions">
            <button v-if="row.status === 'OPEN'" class="btn btn-sm" type="button" :disabled="busyId === row.id" @click="setStatus(row, 'ACKNOWLEDGED')">Acknowledge</button>
            <button v-if="row.status === 'OPEN' || row.status === 'ACKNOWLEDGED'" class="btn btn-sm" type="button" :disabled="busyId === row.id" @click="setStatus(row, 'RESOLVED')">Resolve</button>
            <button v-if="row.status === 'OPEN' || row.status === 'ACKNOWLEDGED'" class="btn btn-sm btn-ghost" type="button" :disabled="busyId === row.id" @click="setStatus(row, 'DISMISSED')">Dismiss</button>
          </div>
        </template>
      </DataTable>
    </section>
  </AsyncBlock>
</template>

<style scoped>
.actions {
  justify-content: flex-end;
  flex-wrap: nowrap;
}
</style>
