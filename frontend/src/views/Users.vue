<!--
  Users (admins). Rebuilt from the legacy User Manager Angular user list / user editor, with Casdoor in place of
  Keycloak: the account (names, e-mail, phone, enabled, password) is created and edited in Casdoor through the API, and
  the assignments (organisation + project the user may act as, region, application policy) are DataSteward's own.
  A user is disabled rather than deleted (Casdoor "forbidden"), which can be undone.
  Organisation filter (legacy user list): users with an assignment at the chosen organisation. As legacy, super users
  (and everyone while User Manager is not set up) can pick any organisation in a delegation or list everyone; others pick
  their selected organisation or one delegated to it (Delegations page). The API does not enforce this, as legacy.
-->
<template>
  <Card role="main" aria-label="Users" class="dsm-full-height-card">
    <template #header>
      <PageHeader :searching="loading" icon="fa-solid fa-users" title="Users" subtitle="Casdoor accounts and their DataSteward assignments" />
    </template>
    <template #content>
      <div class="dsm-flex-table-container">
        <div class="users-header">
          <Button icon="fa-solid fa-plus" text aria-label="Add user" @click="openNew" />
          <Select
            v-model="organisationId"
            :options="organisationOptions"
            option-value="uuid"
            option-label="label"
            filter
            :show-clear="mayListAll"
            :placeholder="mayListAll ? 'All organisations' : 'Organisation'"
            aria-label="Organisation"
            style="min-width: 16rem"
            @change="load"
          />
          <InputText v-model="search" placeholder="Search name or e-mail" @keyup.enter="load" />
          <Button text icon="fa-solid fa-magnifying-glass" aria-label="Search" @click="load" />
        </div>
        <DataTable
          scrollable
          scroll-height="flex"
          style="flex: 1 1 auto; min-height: 0"
          paginator
          :rows="20"
          :rows-per-page-options="[20, 50, 100]"
          :value="users"
          data-key="name"
        >
          <Column field="name" header="User name" sortable>
            <template #body="{ data }">
              <Button class="clickableColumn" text @click="openEdit(data.name)">{{ data.name }}</Button>
            </template>
          </Column>
          <Column header="Name" sortable sort-field="displayName">
            <template #body="{ data }">{{ userLabel(data) }}</template>
          </Column>
          <Column field="email" header="E-mail" sortable />
          <Column header="Status" style="width: 8rem">
            <template #body="{ data }">
              <Tag :severity="data.enabled === false ? 'danger' : 'success'" :value="data.enabled === false ? 'Disabled' : 'Enabled'" />
            </template>
          </Column>
          <Column field="userId" header="Casdoor id" sortable />
        </DataTable>
      </div>
    </template>
  </Card>

  <Dialog v-model:visible="showDialog" modal :closable="true" :header="isNew ? 'Add user' : `User ${form.name}`" class="dsm-fixed-dialog" style="width: min(1000px, 95vw)">
    <h3 class="section">Account (Casdoor)</h3>
    <div class="dsm-editor-grid">
      <div class="dsm-field">
        <label for="umName">User name <span class="req">*</span></label>
        <InputText id="umName" v-model="form.name" :disabled="!isNew" maxlength="100" />
      </div>
      <div class="dsm-field">
        <label for="umFirst">First name</label>
        <InputText id="umFirst" v-model="form.firstName" maxlength="100" />
      </div>
      <div class="dsm-field">
        <label for="umLast">Last name</label>
        <InputText id="umLast" v-model="form.lastName" maxlength="100" />
      </div>
      <div class="dsm-field">
        <label for="umDisplay">Display name</label>
        <InputText id="umDisplay" v-model="form.displayName" maxlength="100" />
      </div>
      <div class="dsm-field span-2">
        <label for="umEmail">E-mail</label>
        <InputText id="umEmail" v-model="form.email" maxlength="100" />
      </div>
      <div class="dsm-field">
        <label for="umPhone">Phone</label>
        <InputText id="umPhone" v-model="form.phone" maxlength="100" />
      </div>
      <div class="dsm-field">
        <label for="umEnabled">Enabled</label>
        <ToggleSwitch input-id="umEnabled" v-model="form.enabled" />
      </div>
      <div class="dsm-field span-2">
        <label for="umPassword">{{ isNew ? 'Password' : 'New password' }} <span v-if="isNew" class="req">*</span>
          <small>(at least 8 characters{{ isNew ? '' : '; leave blank to keep the current one' }})</small></label>
        <Password input-id="umPassword" v-model="form.password" :feedback="false" toggle-mask autocomplete="new-password" />
      </div>
    </div>
    <div class="dialog-actions">
      <Button :label="isNew ? 'Create user' : 'Save account'" :loading="savingAccount" @click="saveAccount" />
    </div>

    <template v-if="!isNew">
      <h3 class="section">DataSteward assignments</h3>
      <div class="dsm-editor-grid">
        <div class="dsm-field span-2">
          <label for="umPolicy">Application policy</label>
          <Select input-id="umPolicy" v-model="assign.applicationPolicyId" :options="policies" option-value="id" option-label="name" show-clear placeholder="None" />
        </div>
        <div class="dsm-field span-2">
          <label for="umRegion">Region</label>
          <Select input-id="umRegion" v-model="assign.regionId" :options="regions" option-value="uuid" option-label="name" show-clear filter placeholder="None" />
        </div>
      </div>
      <div class="assign-header">
        <label>Projects the user may act as (organisation + project)</label>
        <Button text icon="fa-solid fa-plus" label="Add" @click="addRow" />
      </div>
      <DataTable :value="assign.projects" data-key="key" size="small">
        <Column header="Default" style="width: 5rem">
          <template #body="{ data }">
            <RadioButton :model-value="defaultKey" :value="data.key" name="umDefault" @update:model-value="defaultKey = $event" />
          </template>
        </Column>
        <Column header="Organisation">
          <template #body="{ data }">
            <AutoComplete
              v-model="data.organisation"
              :suggestions="orgSuggestions"
              option-label="name"
              force-selection
              placeholder="Search organisations"
              @complete="searchOrgs($event.query)"
            >
              <template #option="{ option }">{{ option.name }} <small v-if="option.odsCode">({{ option.odsCode }})</small></template>
            </AutoComplete>
          </template>
        </Column>
        <Column header="Project">
          <template #body="{ data }">
            <Select v-model="data.projectId" :options="projects" option-value="uuid" option-label="name" filter placeholder="Choose a project" style="width: 100%" />
          </template>
        </Column>
        <Column style="width: 4rem">
          <template #body="{ data }">
            <Button text severity="danger" icon="fa-solid fa-trash" aria-label="Remove assignment" @click="removeRow(data.key)" />
          </template>
        </Column>
      </DataTable>
      <div class="dialog-actions">
        <Button label="Save assignments" :loading="savingAssign" @click="saveAssign" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import Card from 'primevue/card'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import InputText from 'primevue/inputtext'
import Password from 'primevue/password'
import Select from 'primevue/select'
import ToggleSwitch from 'primevue/toggleswitch'
import RadioButton from 'primevue/radiobutton'
import AutoComplete from 'primevue/autocomplete'
import Tag from 'primevue/tag'
import { useToast } from 'primevue/usetoast'
import PageHeader from '@/components/PageHeader.vue'
import {
  createUser,
  getApplicationPolicies,
  getUser,
  getUsers,
  saveAssignments,
  updateUser,
  userLabel,
  accessLevel,
  state as umState,
  userManagerActive,
  type ApplicationPolicy,
  type UmUser,
  type UserProject,
} from '@/services/userManager'
import * as regionService from '@/services/region.service'
import * as projectService from '@/services/project.service'
import * as orgService from '@/services/organisation.service'
import * as delegationService from '@/services/delegation.service'

interface OrgOption {
  uuid: string
  name: string
  odsCode?: string
}
interface Row {
  key: string
  id?: string
  organisation: OrgOption | null
  projectId: string | null
}

const toast = useToast()
const loading = ref(false)
const search = ref('')
const users = ref<UmUser[]>([])
const showDialog = ref(false)
const isNew = ref(false)
const savingAccount = ref(false)
const savingAssign = ref(false)
const form = ref<UmUser>({ name: '' })
const policies = ref<ApplicationPolicy[]>([])
const regions = ref<{ uuid: string; name: string }[]>([])
const projects = ref<{ uuid: string; name: string }[]>([])
const orgSuggestions = ref<OrgOption[]>([])
const assign = ref<{ applicationPolicyId: string | null; regionId: string | null; projects: Row[] }>({
  applicationPolicyId: null,
  regionId: null,
  projects: [],
})
const defaultKey = ref<string | null>(null)
let rowCounter = 0

const route = useRoute()
const organisationId = ref<string | null>(null)
const organisationOptions = ref<{ uuid: string; name: string; label: string }[]>([])
/** Super users (and everyone while User Manager is not set up) may list every user and any delegated organisation. */
const mayListAll = computed(() => !userManagerActive() || accessLevel() === 'Super User')

async function loadOrganisations() {
  const asked = typeof route.query.organisationId === 'string' ? route.query.organisationId : null
  try {
    const own = umState.selected?.organisationId
    const list = mayListAll.value || !own
      ? await delegationService.getAllDelegatedOrganisations()
      : await delegationService.getDelegatedOrganisations(own)
    const options = list.map((o) => ({ uuid: o.uuid, name: o.name, label: o.odsCode ? `${o.name} (${o.odsCode})` : o.name }))
    if (asked && mayListAll.value && !options.some((o) => o.uuid === asked)) {
      try {
        const org = await orgService.getOrganisation(asked)
        options.unshift({ uuid: asked, name: org.name, label: org.name })
      } catch {
        /* unknown organisation: not offered */
      }
    }
    organisationOptions.value = options
    if (asked && options.some((o) => o.uuid === asked)) organisationId.value = asked
    else if (!mayListAll.value) organisationId.value = own && options.some((o) => o.uuid === own) ? own : options[0]?.uuid ?? null
  } catch (err) {
    console.error('Failed to load delegated organisations', err)
    organisationOptions.value = []
  }
}

function errorDetail(err: any): string {
  const status = err?.response?.status
  if (status === 403) return 'Only DataSteward admins can manage users.'
  if (typeof err?.response?.data === 'string' && err.response.data) return err.response.data
  return 'The change was not saved.'
}

async function load() {
  loading.value = true
  try {
    users.value = await getUsers(search.value.trim() || undefined, organisationId.value ?? undefined)
  } catch (err) {
    console.error('Failed to load users', err)
    toast.add({ severity: 'error', summary: 'Could not load users', detail: errorDetail(err), life: 5000 })
  } finally {
    loading.value = false
  }
}

async function loadPickers() {
  if (policies.value.length || regions.value.length) return
  const [p, r, pr] = await Promise.all([
    getApplicationPolicies(),
    regionService.getAllRegions(),
    projectService.getAllProjects(),
  ])
  policies.value = p
  regions.value = r
  projects.value = pr
}

function openNew() {
  isNew.value = true
  form.value = { name: '', enabled: true, password: '' }
  showDialog.value = true
}

async function openEdit(name: string) {
  try {
    const [detail] = await Promise.all([getUser(name), loadPickers()])
    isNew.value = false
    form.value = { ...detail.user, enabled: detail.user.enabled !== false, password: '' }
    setAssignments(detail.projects, detail.regionId, detail.applicationPolicyId)
    showDialog.value = true
  } catch (err) {
    console.error('Failed to load user', err)
    toast.add({ severity: 'error', summary: 'Could not load the user', detail: errorDetail(err), life: 5000 })
  }
}

function setAssignments(list: UserProject[], regionId: string | null, policyId: string | null) {
  const rows: Row[] = list.map((p) => ({
    key: `r${++rowCounter}`,
    id: p.id,
    organisation: { uuid: p.organisationId, name: p.organisationName ?? p.organisationId },
    projectId: p.projectId,
  }))
  assign.value = { applicationPolicyId: policyId, regionId, projects: rows }
  const def = list.findIndex((p) => p.default)
  defaultKey.value = def >= 0 ? rows[def].key : rows[0]?.key ?? null
}

async function saveAccount() {
  const u = form.value
  if (!u.name?.trim()) {
    toast.add({ severity: 'error', summary: 'A user name is required', life: 4000 })
    return
  }
  if (isNew.value && (u.password ?? '').length < 8) {
    toast.add({ severity: 'error', summary: 'A password of at least 8 characters is required', life: 4000 })
    return
  }
  savingAccount.value = true
  try {
    const body: UmUser = { ...u, password: u.password ? u.password : undefined }
    if (isNew.value) {
      const created = await createUser(body)
      toast.add({ severity: 'success', summary: 'User created', detail: created.name, life: 3000 })
      await load()
      await openEdit(created.name)
    } else {
      await updateUser(body)
      form.value.password = ''
      toast.add({ severity: 'success', summary: 'Account saved', life: 3000 })
      await load()
    }
  } catch (err) {
    console.error('Failed to save user', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: errorDetail(err), life: 6000 })
  } finally {
    savingAccount.value = false
  }
}

async function searchOrgs(query: string) {
  try {
    orgSuggestions.value = (await orgService.searchOrganisations(query, 'organisations', 1, 20)).map((o) => ({
      uuid: o.uuid,
      name: o.name,
      odsCode: o.odsCode,
    }))
  } catch {
    orgSuggestions.value = []
  }
}

function addRow() {
  const org = organisationOptions.value.find((o) => o.uuid === organisationId.value)
  const row: Row = { key: `r${++rowCounter}`, organisation: org ? { uuid: org.uuid, name: org.name } : null, projectId: null }
  assign.value.projects.push(row)
  if (!defaultKey.value) defaultKey.value = row.key
}

function removeRow(key: string) {
  assign.value.projects = assign.value.projects.filter((r) => r.key !== key)
  if (defaultKey.value === key) defaultKey.value = assign.value.projects[0]?.key ?? null
}

async function saveAssign() {
  const rows = assign.value.projects
  if (rows.some((r) => !r.organisation?.uuid || !r.projectId)) {
    toast.add({ severity: 'error', summary: 'Every assignment needs an organisation and a project', life: 4000 })
    return
  }
  savingAssign.value = true
  try {
    const res = await saveAssignments({
      name: form.value.name,
      projects: rows.map((r) => ({
        id: r.id,
        organisationId: r.organisation!.uuid,
        projectId: r.projectId!,
        default: r.key === defaultKey.value,
      })),
      regionId: assign.value.regionId ?? '',
      applicationPolicyId: assign.value.applicationPolicyId ?? '',
    })
    setAssignments(res.projects, res.regionId, res.applicationPolicyId)
    form.value.userId = res.userId
    toast.add({ severity: 'success', summary: 'Assignments saved', life: 3000 })
    await load()
  } catch (err) {
    console.error('Failed to save assignments', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: errorDetail(err), life: 6000 })
  } finally {
    savingAssign.value = false
  }
}

onMounted(async () => {
  await loadOrganisations()
  await load()
})
</script>

<style scoped>
.users-header {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 0.5rem;
  flex: 0 0 auto;
}
.section {
  margin: 1rem 0 0.5rem;
  font-size: 1rem;
}
.dialog-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 0.75rem;
}
.assign-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 0.75rem 0 0.25rem;
  font-weight: bold;
  font-size: 0.875rem;
}
</style>
