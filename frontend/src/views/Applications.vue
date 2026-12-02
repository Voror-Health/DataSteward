<!--
  Applications (User Manager configuration). Port of the legacy User Manager "Configuration" page with its application
  editor and application policy editor:
  - Applications tab: the UM applications, and the access profiles of the selected one.
  - Application policies tab: named sets of access profiles. Users and projects are given a policy (Users page /
    Project page); an assignment grants the profiles that the user's policy and the project's policy both contain.
  Everyone may look; the add / edit / delete controls need edit rights (services/admin.ts) and the API checks the
  Casdoor admin roles.
-->
<template>
  <Card role="main" aria-label="Applications" class="dsm-full-height-card">
    <template #header>
      <PageHeader :searching="loading" icon="fa-solid fa-cubes" title="Applications"
        subtitle="User Manager applications, access profiles and application policies" />
    </template>
    <template #content>
      <TabView>
        <!-- ---------------------------------------------------------------- applications -->
        <TabPanel header="Applications">
          <div class="toolbar">
            <Button v-if="canEdit" text icon="fa-solid fa-plus" label="Add application" @click="openApp(null)" />
          </div>
          <DataTable :value="applications" data-key="id" size="small" selection-mode="single" v-model:selection="selectedApp"
            @row-select="loadApp" :meta-key-selection="false">
            <Column field="name" header="Name" sortable />
            <Column field="description" header="Description" />
            <Column field="profileCount" header="Access profiles" style="width: 9rem" />
            <Column v-if="canEdit" style="width: 7rem">
              <template #body="{ data }">
                <Button text icon="fa-solid fa-pen" aria-label="Edit application" @click.stop="openApp(data)" />
                <Button text severity="danger" icon="fa-solid fa-trash" aria-label="Delete application"
                  @click.stop="confirm(`Delete the application ${data.name} and its ${data.profileCount} access profile(s)? They are also taken out of every policy, so nobody keeps that access.`, () => removeApp(data))" />
              </template>
            </Column>
          </DataTable>

          <template v-if="selectedApp">
            <div class="sub-header">
              <h3>Access profiles of {{ selectedApp.name }}</h3>
              <Button v-if="canEdit" text icon="fa-solid fa-plus" label="Add profile" @click="openProfile(null)" />
            </div>
            <DataTable :value="appProfiles" data-key="id" size="small">
              <Column field="name" header="Name" sortable />
              <Column field="description" header="Description" />
              <Column header="Super user" style="width: 8rem">
                <template #body="{ data }"><Tag v-if="data.superUser" severity="warn" value="Super user" /></template>
              </Column>
              <Column v-if="canEdit" style="width: 7rem">
                <template #body="{ data }">
                  <Button text icon="fa-solid fa-pen" aria-label="Edit profile" @click="openProfile(data)" />
                  <Button text severity="danger" icon="fa-solid fa-trash" aria-label="Delete profile" @click="askRemoveProfile(data)" />
                </template>
              </Column>
            </DataTable>
          </template>
        </TabPanel>

        <!-- ---------------------------------------------------------------- policies -->
        <TabPanel header="Application policies">
          <div class="toolbar">
            <Button v-if="canEdit" text icon="fa-solid fa-plus" label="Add policy" @click="openPolicy(null)" />
          </div>
          <DataTable :value="policies" data-key="id" size="small" selection-mode="single" v-model:selection="selectedPolicy"
            @row-select="loadPolicy" :meta-key-selection="false">
            <Column field="name" header="Name" sortable />
            <Column field="description" header="Description" />
            <Column field="jobCategoryName" header="Job category" sortable />
            <Column field="profileCount" header="Profiles" style="width: 6rem" />
            <Column field="userCount" header="Users" style="width: 6rem" />
            <Column field="projectCount" header="Projects" style="width: 6rem" />
            <Column v-if="canEdit" style="width: 7rem">
              <template #body="{ data }">
                <Button text icon="fa-solid fa-pen" aria-label="Edit policy" @click.stop="openPolicy(data)" />
                <Button text severity="danger" icon="fa-solid fa-trash" aria-label="Delete policy"
                  :disabled="data.userCount > 0 || data.projectCount > 0"
                  :title="data.userCount > 0 || data.projectCount > 0 ? 'Still given to users or projects' : 'Delete policy'"
                  @click.stop="confirm(`Delete the policy ${data.name}?`, () => removePolicy(data))" />
              </template>
            </Column>
          </DataTable>

          <template v-if="selectedPolicy">
            <div class="sub-header">
              <h3>Access profiles granted by {{ selectedPolicy.name }}</h3>
              <Button v-if="canEdit" label="Save profiles" :loading="savingProfiles" :disabled="!profilesChanged" @click="savePolicyProfiles" />
            </div>
            <p class="hint">
              A user's project assignment grants the profiles that both the user's policy and the project's policy contain.
            </p>
            <DataTable :value="allProfiles" data-key="id" size="small" v-model:selection="policyProfileSelection"
              :row-group-mode="'subheader'" group-rows-by="applicationName" sort-field="applicationName" :sort-order="1">
              <Column v-if="canEdit" selection-mode="multiple" style="width: 3rem" />
              <Column v-else style="width: 3rem">
                <template #body="{ data }"><i v-if="selectedIds.has(data.id)" class="fa-solid fa-check"></i></template>
              </Column>
              <Column field="applicationName" header="Application" />
              <Column field="name" header="Profile" />
              <Column header="Super user" style="width: 8rem">
                <template #body="{ data }"><Tag v-if="data.superUser" severity="warn" value="Super user" /></template>
              </Column>
              <template #groupheader="{ data }"><strong>{{ data.applicationName }}</strong></template>
            </DataTable>
          </template>
        </TabPanel>
      </TabView>
    </template>
  </Card>

  <!-- application dialog -->
  <Dialog v-model:visible="appDialog" modal :header="appForm.id ? 'Edit application' : 'Add application'" style="width: min(600px, 95vw)">
    <div class="dsm-editor-grid">
      <div class="dsm-field span-full">
        <label for="appName">Name <span class="req">*</span></label>
        <InputText id="appName" v-model="appForm.name" maxlength="100" />
        <small v-if="appForm.id && appForm.name !== appForm.originalName" class="warn">
          Apps find their application by name (e.g. record-viewer, eds-dsa-manager). Renaming it changes who has access in that app.
        </small>
      </div>
      <div class="dsm-field span-full">
        <label for="appDesc">Description</label>
        <Textarea id="appDesc" v-model="appForm.description" rows="3" maxlength="500" />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="appDialog = false" />
      <Button label="Save" :loading="saving" @click="saveApp" />
    </template>
  </Dialog>

  <!-- profile dialog -->
  <Dialog v-model:visible="profileDialog" modal :header="profileForm.id ? 'Edit access profile' : 'Add access profile'" style="width: min(600px, 95vw)">
    <div class="dsm-editor-grid">
      <div class="dsm-field span-full">
        <label for="profName">Name <span class="req">*</span></label>
        <InputText id="profName" v-model="profileForm.name" maxlength="100" />
        <small v-if="profileForm.id && profileForm.name !== profileForm.originalName" class="warn">
          Apps check profiles by name (e.g. Viewer, Admin, record-viewer). Renaming one changes who has access in that app.
        </small>
      </div>
      <div class="dsm-field span-full">
        <label for="profDesc">Description</label>
        <Textarea id="profDesc" v-model="profileForm.description" rows="3" maxlength="500" />
      </div>
      <div class="dsm-field">
        <label for="profSuper">Grants super user</label>
        <ToggleSwitch input-id="profSuper" v-model="profileForm.superUser" />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="profileDialog = false" />
      <Button label="Save" :loading="saving" @click="saveProfileForm" />
    </template>
  </Dialog>

  <!-- policy dialog -->
  <Dialog v-model:visible="policyDialog" modal :header="policyForm.id ? 'Edit application policy' : 'Add application policy'" style="width: min(600px, 95vw)">
    <div class="dsm-editor-grid">
      <div class="dsm-field span-full">
        <label for="polName">Name <span class="req">*</span></label>
        <InputText id="polName" v-model="policyForm.name" maxlength="100" />
      </div>
      <div class="dsm-field span-full">
        <label for="polDesc">Description</label>
        <Textarea id="polDesc" v-model="policyForm.description" rows="3" maxlength="1000" />
      </div>
      <div class="dsm-field span-full">
        <label for="polJob">Job category <span class="req">*</span></label>
        <Select input-id="polJob" v-model="policyForm.jobCategoryId" :options="jobCategories" option-value="id" option-label="name" placeholder="Choose" />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="policyDialog = false" />
      <Button label="Save" :loading="saving" @click="savePolicyForm" />
    </template>
  </Dialog>

  <!-- confirmation -->
  <Dialog v-model:visible="confirmVisible" modal header="Confirm delete" class="dialog-confirmation" style="width: min(520px, 95vw)">
    <div>{{ confirmText }}</div>
    <template #footer>
      <Button text label="Cancel" @click="confirmVisible = false" />
      <Button severity="danger" label="Delete" :loading="saving" @click="runConfirmed" />
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import Card from 'primevue/card'
import TabView from 'primevue/tabview'
import TabPanel from 'primevue/tabpanel'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import Select from 'primevue/select'
import ToggleSwitch from 'primevue/toggleswitch'
import Tag from 'primevue/tag'
import { useToast } from 'primevue/usetoast'
import PageHeader from '@/components/PageHeader.vue'
import { isDataStewardAdmin } from '@/services/admin'
import * as appService from '@/services/applications'
import type { AccessProfile, Application, JobCategory, Policy } from '@/services/applications'

const toast = useToast()
const canEdit = computed(() => isDataStewardAdmin())
const loading = ref(false)
const saving = ref(false)

const applications = ref<Application[]>([])
const selectedApp = ref<Application | null>(null)
const appProfiles = ref<AccessProfile[]>([])

const policies = ref<Policy[]>([])
const selectedPolicy = ref<Policy | null>(null)
const allProfiles = ref<AccessProfile[]>([])
const jobCategories = ref<JobCategory[]>([])
const policyProfileSelection = ref<AccessProfile[]>([])
const savedProfileIds = ref<string[]>([])
const savingProfiles = ref(false)
const selectedIds = computed(() => new Set(policyProfileSelection.value.map((p) => p.id)))
const profilesChanged = computed(() => {
  const now = [...selectedIds.value].sort().join(',')
  return now !== [...savedProfileIds.value].sort().join(',')
})

function fail(summary: string, err: any, what: string) {
  console.error(summary, err)
  toast.add({ severity: 'error', summary, detail: appService.apiErrorDetail(err, what), life: 6000 })
}

async function loadAll() {
  loading.value = true
  try {
    const [a, p, profiles, jc] = await Promise.all([
      appService.getApplications(),
      appService.getPolicies(),
      appService.getAllProfiles(),
      appService.getJobCategories(),
    ])
    applications.value = a
    policies.value = p
    allProfiles.value = profiles
    jobCategories.value = jc
    if (selectedApp.value) {
      selectedApp.value = a.find((x) => x.id === selectedApp.value!.id) ?? null
      if (selectedApp.value) await loadApp()
    }
    if (selectedPolicy.value) {
      selectedPolicy.value = p.find((x) => x.id === selectedPolicy.value!.id) ?? null
      if (selectedPolicy.value) await loadPolicy()
    }
  } catch (err) {
    fail('Could not load applications', err, 'applications')
  } finally {
    loading.value = false
  }
}

async function loadApp() {
  if (!selectedApp.value) return
  try {
    appProfiles.value = (await appService.getApplication(selectedApp.value.id)).profiles
  } catch (err) {
    fail('Could not load the access profiles', err, 'applications')
  }
}

async function loadPolicy() {
  if (!selectedPolicy.value) return
  try {
    const detail = await appService.getPolicy(selectedPolicy.value.id)
    const ids = new Set(detail.profiles.map((p) => p.id))
    policyProfileSelection.value = allProfiles.value.filter((p) => ids.has(p.id))
    savedProfileIds.value = [...ids]
  } catch (err) {
    fail('Could not load the policy', err, 'policies')
  }
}

// ---------------------------------------------------------------- confirmation

const confirmVisible = ref(false)
const confirmText = ref('')
let confirmAction: (() => Promise<void>) | null = null

function confirm(text: string, action: () => Promise<void>) {
  confirmText.value = text
  confirmAction = action
  confirmVisible.value = true
}

async function runConfirmed() {
  if (!confirmAction) return
  saving.value = true
  try {
    await confirmAction()
    confirmVisible.value = false
  } finally {
    saving.value = false
  }
}

// ---------------------------------------------------------------- applications

const appDialog = ref(false)
const appForm = ref({ id: '', name: '', description: '', originalName: '', applicationTree: '' })

function openApp(app: Application | null) {
  appForm.value = app
    ? { id: app.id, name: app.name, description: app.description, originalName: app.name, applicationTree: app.applicationTree ?? '' }
    : { id: '', name: '', description: '', originalName: '', applicationTree: '' }
  appDialog.value = true
}

async function saveApp() {
  if (!appForm.value.name.trim()) {
    toast.add({ severity: 'error', summary: 'A name is required', life: 4000 })
    return
  }
  saving.value = true
  try {
    const f = appForm.value
    const id = await appService.saveApplication({
      id: f.id || undefined,
      name: f.name,
      description: f.description,
      applicationTree: f.applicationTree || undefined,
    })
    appDialog.value = false
    toast.add({ severity: 'success', summary: 'Application saved', life: 3000 })
    await loadAll()
    if (!f.id) {
      selectedApp.value = applications.value.find((a) => a.id === id) ?? null
      await loadApp()
    }
  } catch (err) {
    fail('Not saved', err, 'applications')
  } finally {
    saving.value = false
  }
}

async function removeApp(app: Application) {
  try {
    await appService.deleteApplications([app.id])
    toast.add({ severity: 'success', summary: 'Application deleted', detail: app.name, life: 3000 })
    if (selectedApp.value?.id === app.id) selectedApp.value = null
    await loadAll()
  } catch (err) {
    fail('Not deleted', err, 'applications')
  }
}

// ---------------------------------------------------------------- profiles

const profileDialog = ref(false)
const profileForm = ref({ id: '', name: '', description: '', superUser: false, originalName: '' })

function openProfile(p: AccessProfile | null) {
  profileForm.value = p
    ? { id: p.id, name: p.name, description: p.description, superUser: p.superUser, originalName: p.name }
    : { id: '', name: '', description: '', superUser: false, originalName: '' }
  profileDialog.value = true
}

async function saveProfileForm() {
  if (!selectedApp.value) return
  if (!profileForm.value.name.trim()) {
    toast.add({ severity: 'error', summary: 'A name is required', life: 4000 })
    return
  }
  saving.value = true
  try {
    const f = profileForm.value
    await appService.saveProfile({
      id: f.id || undefined,
      applicationId: selectedApp.value.id,
      name: f.name,
      description: f.description,
      superUser: f.superUser,
    })
    profileDialog.value = false
    toast.add({ severity: 'success', summary: 'Access profile saved', life: 3000 })
    await loadAll()
  } catch (err) {
    fail('Not saved', err, 'access profiles')
  } finally {
    saving.value = false
  }
}

async function askRemoveProfile(p: AccessProfile) {
  let used: string[] = []
  try {
    used = await appService.getProfilePolicies(p.id)
  } catch {
    /* the confirmation just doesn't list them */
  }
  const where = used.length ? ` It is taken out of these policies: ${used.join(', ')}.` : ''
  confirm(`Delete the access profile ${p.name}?${where}`, async () => {
    try {
      await appService.deleteProfile(p.id)
      toast.add({ severity: 'success', summary: 'Access profile deleted', detail: p.name, life: 3000 })
      await loadAll()
    } catch (err) {
      fail('Not deleted', err, 'access profiles')
    }
  })
}

// ---------------------------------------------------------------- policies

const policyDialog = ref(false)
const policyForm = ref({ id: '', name: '', description: '', jobCategoryId: '' as string | null })

function openPolicy(p: Policy | null) {
  policyForm.value = p
    ? { id: p.id, name: p.name, description: p.description, jobCategoryId: p.jobCategoryId }
    : { id: '', name: '', description: '', jobCategoryId: jobCategories.value[0]?.id ?? null }
  policyDialog.value = true
}

async function savePolicyForm() {
  const f = policyForm.value
  if (!f.name.trim() || !f.jobCategoryId) {
    toast.add({ severity: 'error', summary: 'A name and a job category are required', life: 4000 })
    return
  }
  saving.value = true
  try {
    const id = await appService.savePolicy({ id: f.id || undefined, name: f.name, description: f.description, jobCategoryId: f.jobCategoryId })
    policyDialog.value = false
    toast.add({ severity: 'success', summary: 'Application policy saved', life: 3000 })
    await loadAll()
    if (!f.id) {
      selectedPolicy.value = policies.value.find((p) => p.id === id) ?? null
      await loadPolicy()
    }
  } catch (err) {
    fail('Not saved', err, 'policies')
  } finally {
    saving.value = false
  }
}

async function removePolicy(p: Policy) {
  try {
    await appService.deletePolicy(p.id)
    toast.add({ severity: 'success', summary: 'Application policy deleted', detail: p.name, life: 3000 })
    if (selectedPolicy.value?.id === p.id) selectedPolicy.value = null
    await loadAll()
  } catch (err) {
    fail('Not deleted', err, 'policies')
  }
}

async function savePolicyProfiles() {
  if (!selectedPolicy.value) return
  savingProfiles.value = true
  try {
    await appService.setPolicyProfiles(selectedPolicy.value.id, [...selectedIds.value])
    toast.add({ severity: 'success', summary: 'Profiles saved', detail: selectedPolicy.value.name, life: 3000 })
    await loadAll()
  } catch (err) {
    fail('Not saved', err, 'policies')
  } finally {
    savingProfiles.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 0.5rem;
}
.sub-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 1.25rem 0 0.5rem;
}
.sub-header h3 {
  margin: 0;
  font-size: 1rem;
}
.hint {
  margin: 0 0 0.5rem;
  font-size: 0.875rem;
  opacity: 0.8;
}
.warn {
  color: var(--p-orange-600, #c2410c);
}
</style>
