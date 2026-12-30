<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { usersApi } from '@/api/endpoints'
import type { Role, User, UserCreateInput, UserStatus } from '@/api/types'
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
import { useReferenceStore } from '@/stores/reference'
import { useSessionStore } from '@/stores/session'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'

/** UC02 Manage Users (Dev A). */
const session = useSessionStore()
const reference = useReferenceStore()
const toast = useToastStore()

const filters = reactive({ role: '' as '' | Role, status: '' as '' | UserStatus, q: '' })
const { data, error, loading, run } = useAsync(() =>
  usersApi.list({ role: filters.role || undefined, status: filters.status || undefined, q: filters.q.trim() || undefined }),
)
let timer = 0
watch(filters, () => {
  window.clearTimeout(timer)
  timer = window.setTimeout(() => void run(), 250)
})
onMounted(() => {
  void Promise.all([reference.loadSites(), reference.loadRegions(), reference.loadSuppliers()]).catch(() => undefined)
})

// ------------------------------------------------------------ create / edit
const editing = ref<User | null>(null)
const showForm = ref(false)
const form = reactive<UserCreateInput>({
  firstName: '',
  lastName: '',
  email: '',
  phone: null,
  role: 'PHARMACIST',
  siteId: null,
  regionId: null,
  supplierId: null,
  initialPassword: '',
})
const save = useAction((input: UserCreateInput) => {
  if (!editing.value) return usersApi.create(input)
  const { initialPassword: _password, ...profile } = input
  return usersApi.update(editing.value.id, { ...profile, version: editing.value.version })
})

/** Which attachment each role needs (same rule as AccountAccess on the backend). */
const needsSite = computed(() => form.role === 'PHARMACIST')
const needsRegion = computed(() => form.role === 'REGIONAL_PLANNER')
const needsSupplier = computed(() => form.role === 'SUPPLIER' || form.role === 'PARTNER')
watch(
  () => form.role,
  () => {
    if (!needsSite.value && !needsRegion.value) form.siteId = null
    if (!needsRegion.value) form.regionId = null
    if (!needsSupplier.value) form.supplierId = null
  },
)

const availableSites = computed(() => (reference.sites ?? []).filter(site =>
  needsRegion.value ? site.regionId === form.regionId : site.active,
))
watch(() => form.regionId, () => {
  if (needsRegion.value && !availableSites.value.some(site => site.id === form.siteId)) form.siteId = null
})

function openCreate() {
  editing.value = null
  Object.assign(form, { firstName: '', lastName: '', email: '', phone: null, role: 'PHARMACIST', siteId: null, regionId: null, supplierId: null, initialPassword: '' })
  save.reset()
  showForm.value = true
}
function openEdit(user: User) {
  editing.value = user
  Object.assign(form, {
    firstName: user.firstName,
    lastName: user.lastName,
    email: user.email,
    phone: user.phone,
    role: user.role,
    siteId: user.siteId,
    regionId: user.regionId,
    supplierId: user.supplierId,
    initialPassword: '',
  })
  save.reset()
  showForm.value = true
}

const formValid = computed(
  () =>
    form.firstName.trim() &&
    form.lastName.trim() &&
    /^\S+@\S+\.\S+$/.test(form.email) &&
    (!needsSite.value || form.siteId !== null) &&
    (!needsRegion.value || form.regionId !== null) &&
    (!needsSupplier.value || form.supplierId !== null) &&
    (editing.value || form.initialPassword.length >= 12),
)

async function submit() {
  if (!formValid.value) return
  const payload = { ...form, email: form.email.trim(), phone: form.phone?.trim() || null }
  const previous = editing.value
  if (previous && (previous.role !== payload.role || previous.siteId !== payload.siteId ||
      previous.regionId !== payload.regionId || previous.supplierId !== payload.supplierId)) {
    const scope = [
      reference.regions?.find(region => region.id === payload.regionId)?.name,
      reference.sites?.find(site => site.id === payload.siteId)?.name,
      reference.suppliers?.find(company => company.id === payload.supplierId)?.name,
    ].filter(Boolean).join(' / ') || '—'
    if (!window.confirm(`Change access for ${previous.email}?\n${previous.role} · ${attachment(previous)}\n→ ${payload.role} · ${scope}`)) return
  }
  const saved = await save.execute(payload)
  if (saved) {
    toast.success(editing.value ? `${saved.email} updated.` : `${saved.email} created.`)
    showForm.value = false
    void run()
  }
}

// ------------------------------------------------------------ status and password
async function toggle(user: User) {
  const deactivate = user.status === 'ACTIVE'
  let reason = ''
  if (deactivate) {
    const answer = window.prompt(`Deactivate ${user.email}? Enter a reason (450 characters maximum).`)
    if (answer === null) return
    reason = answer.trim()
    if (!reason || reason.length > 450) {
      toast.error('Enter a reason of up to 450 characters.')
      return
    }
  } else if (!window.confirm(`Activate ${user.email}?`)) return
  try {
    await (deactivate ? usersApi.deactivate(user, reason) : usersApi.reactivate(user))
    toast.success(`${user.email} ${deactivate ? 'deactivated' : 'reactivated'}.`)
    void run()
  } catch (caught) {
    toast.error(toApiError(caught).message)
  }
}

const resetting = ref<User | null>(null)
const newPassword = ref('')
const reset = useAction((user: User, password: string) => usersApi.resetPassword(user, password))
async function submitReset() {
  if (!resetting.value || newPassword.value.length < 12) return
  await reset.execute(resetting.value, newPassword.value)
  if (!reset.error.value) {
    toast.success(`Password of ${resetting.value.email} reset.`)
    resetting.value = null
    newPassword.value = ''
    void run()
  }
}

function attachment(user: User): string {
  return [user.regionName, user.siteName, user.supplierName].filter(Boolean).join(' / ') || '—'
}

const columns: Column[] = [
  { key: 'name', label: 'Name' },
  { key: 'role', label: 'Role' },
  { key: 'attachment', label: 'Site / region / company', optional: true },
  { key: 'lastLogin', label: 'Last sign-in', optional: true },
  { key: 'status', label: 'Status' },
  { key: 'actions', label: '', align: 'right' },
]
</script>

<template>
  <PageHeader title="Users" subtitle="Accounts, roles and the scope each role gives access to.">
    <template #actions>
      <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="16" /> New user</button>
    </template>
  </PageHeader>

  <section class="card card-body filters">
    <FormField label="Search"><input v-model="filters.q" class="input" type="search" placeholder="Name or email" /></FormField>
    <FormField label="Role">
      <select v-model="filters.role" class="select">
        <option value="">All roles</option>
        <option v-for="option in enumOptions('role')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
    <FormField label="Status">
      <select v-model="filters.status" class="select">
        <option value="">All statuses</option>
        <option v-for="option in enumOptions('userStatus')" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </FormField>
  </section>

  <AsyncBlock :loading="loading" :error="error" :has-data="!!data" @retry="run">
    <section v-if="data" class="card">
      <DataTable :columns="columns" :rows="data" :row-key="(row) => row.id" :row-class="(row) => (row.status === 'INACTIVE' ? 'row-muted' : undefined)" empty-title="No user matches">
        <template #cell-name="{ row }"><strong>{{ row.firstName }} {{ row.lastName }}</strong><div class="faint">{{ row.email }}</div></template>
        <template #cell-role="{ row }"><StatusBadge kind="role" :value="row.role" /></template>
        <template #cell-attachment="{ row }">{{ attachment(row) }}</template>
        <template #cell-lastLogin="{ row }"><span class="nowrap">{{ formatDateTime(row.lastLogin) }}</span></template>
        <template #cell-status="{ row }"><StatusBadge kind="userStatus" :value="row.status" /></template>
        <template #cell-actions="{ row }">
          <div class="row actions">
            <button class="btn btn-sm btn-ghost btn-icon" type="button" title="Edit" @click="openEdit(row)"><AppIcon name="edit" :size="15" /></button>
            <button class="btn btn-sm btn-ghost btn-icon" type="button" title="Reset password" :disabled="row.status === 'INACTIVE'" @click="reset.reset(); newPassword = ''; resetting = row"><AppIcon name="key" :size="15" /></button>
            <button
              v-if="row.id !== session.me?.id"
              class="btn btn-sm"
              type="button"
              @click="toggle(row)"
            >
              {{ row.status === 'ACTIVE' ? 'Deactivate' : row.status === 'PENDING' ? 'Activate' : 'Reactivate' }}
            </button>
          </div>
        </template>
      </DataTable>
    </section>
  </AsyncBlock>

  <ModalDialog v-if="showForm" :title="editing ? `Edit ${editing.email}` : 'New user'" width="620px" @close="showForm = false">
    <div v-if="save.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ save.error.value.message }}</p></div>
    <form id="user-form" class="stack" novalidate @submit.prevent="submit">
      <div class="grid-2">
        <FormField label="First name" required :error="save.error.value?.fieldError('firstName')"><input v-model="form.firstName" class="input" maxlength="50" /></FormField>
        <FormField label="Last name" required :error="save.error.value?.fieldError('lastName')"><input v-model="form.lastName" class="input" maxlength="50" /></FormField>
        <FormField label="Email" required :error="save.error.value?.fieldError('email')"><input v-model="form.email" class="input" type="email" maxlength="120" /></FormField>
        <FormField label="Phone"><input v-model="form.phone" class="input" type="tel" maxlength="20" /></FormField>
      </div>
      <FormField label="Role" required>
        <select v-model="form.role" class="select">
          <option v-for="option in enumOptions('role')" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
      </FormField>
      <FormField v-if="needsSite || needsRegion" label="Site" :required="needsSite" :error="save.error.value?.fieldError('siteId')">
        <select v-model.number="form.siteId" class="select">
          <option :value="null" :disabled="needsSite">{{ needsSite ? 'Choose a site' : 'All sites in region' }}</option>
          <option v-for="site in availableSites" :key="site.id" :value="site.id">{{ site.name }}</option>
        </select>
      </FormField>
      <FormField v-if="needsRegion" label="Region" required hint="A planner sees the sites of this region only." :error="save.error.value?.fieldError('regionId')">
        <select v-model.number="form.regionId" class="select">
          <option :value="null" disabled>Choose a region</option>
          <option v-for="region in reference.regions ?? []" :key="region.id" :value="region.id">{{ region.name }}</option>
        </select>
      </FormField>
      <FormField v-if="needsSupplier" label="Company" required hint="Suppliers and carriers see the orders of their company only." :error="save.error.value?.fieldError('supplierId')">
        <select v-model.number="form.supplierId" class="select">
          <option :value="null" disabled>Choose a company</option>
          <option v-for="supplier in reference.suppliers ?? []" :key="supplier.id" :value="supplier.id">{{ supplier.name }}</option>
        </select>
      </FormField>
      <FormField v-if="!editing" label="Initial password" required hint="At least 12 characters. Only its hash is stored." :error="save.error.value?.fieldError('initialPassword')">
        <input v-model="form.initialPassword" class="input" type="password" autocomplete="new-password" />
      </FormField>
    </form>
    <template #footer>
      <button class="btn" type="button" @click="showForm = false">Cancel</button>
      <button class="btn btn-primary" type="submit" form="user-form" :disabled="save.busy.value || !formValid">{{ save.busy.value ? 'Saving…' : 'Save' }}</button>
    </template>
  </ModalDialog>

  <ModalDialog v-if="resetting" :title="`Reset password · ${resetting.email}`" @close="resetting = null">
    <div v-if="reset.error.value" class="banner banner-danger" role="alert"><AppIcon name="alert" /><p>{{ reset.error.value.message }}</p></div>
    <FormField label="New password" required hint="At least 12 characters. Give it to the user through a secure channel.">
      <input v-model="newPassword" class="input" type="password" autocomplete="new-password" />
    </FormField>
    <template #footer>
      <button class="btn" type="button" @click="resetting = null">Cancel</button>
      <button class="btn btn-primary" type="button" :disabled="reset.busy.value || newPassword.length < 12" @click="submitReset">Reset</button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.actions {
  justify-content: flex-end;
  flex-wrap: nowrap;
}
</style>
