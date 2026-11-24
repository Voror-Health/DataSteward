<!--
  Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Project/ProjectEditor.vue.
  Used read-only (editable=false) on ProjectDetail and in edit mode there, and for "Add project" on Projects.

  Differences from legacy:
  - Project lead / technical lead pickers list the Casdoor users; lead_user / technical_lead_user store the Casdoor
    user id. A lead id with no matching user is shown as "unknown user" and kept.
  - The application policy (legacy setProjectApplicationPolicy) is saved with POST /project/applicationPolicy
    after the project itself.
  - "authorised?" only says whether the project is authorised; the API records who (the Casdoor user name) and
    when, and keeps the original authoriser while it stays ticked.
  - Config name: every space becomes "_" (legacy replaced one at a time as you typed); the server does the same.
  - The start/end date check compares the right dates (legacy compared start with start).
-->
<template>
  <div class="project-editor">
    <div class="row">
      <div class="dsm-field half">
        <label for="projectName">Name <span style="color:red">*</span></label>
        <InputText id="projectName" v-model="displayed.name" :disabled="!editable" :invalid="editable && touched && !displayed.name?.trim()" maxlength="100" style="width:100%" />
      </div>
      <div class="dsm-field half">
        <label for="projectBusinessCase">Business case</label>
        <Dropdown id="projectBusinessCase" v-model="displayed.businessCaseStatus" :options="businessCaseStatusOptions" option-value="num" option-label="name" show-clear :disabled="!editable" style="width:100%" />
      </div>
    </div>
    <div class="row">
      <div class="dsm-field half">
        <label for="projectSummary">Summary</label>
        <Textarea id="projectSummary" v-model="displayed.summary" rows="4" maxlength="500" :disabled="!editable" style="width:100%; resize:none" />
      </div>
      <div class="dsm-field half">
        <label for="projectObjectives">Objectives</label>
        <Textarea id="projectObjectives" v-model="displayed.objectives" rows="4" maxlength="500" :disabled="!editable" style="width:100%; resize:none" />
      </div>
    </div>
    <div class="row">
      <div class="dsm-field quarter">
        <label for="projectStorageProtocol">Storage protocol</label>
        <Dropdown id="projectStorageProtocol" v-model="displayed.storageProtocolId" :options="storageProtocolOptions" option-value="num" option-label="name" :disabled="!editable" style="width:100%" />
      </div>
      <div class="dsm-field quarter">
        <label for="projectConsentModel">Patient consent model</label>
        <Dropdown id="projectConsentModel" v-model="displayed.consentModelId" :options="consentModelOptions" option-value="num" option-label="name" show-clear :disabled="!editable" style="width:100%" />
      </div>
      <div class="dsm-field quarter">
        <label for="projectDeidentification">De-identification level</label>
        <Dropdown id="projectDeidentification" v-model="displayed.deidentificationLevel" :options="deidentificationLevelOptions" option-value="num" option-label="name" show-clear :disabled="!editable" style="width:100%" />
      </div>
      <div class="dsm-field quarter">
        <label for="projectType">Project type</label>
        <Dropdown id="projectType" v-model="displayed.projectTypeId" :options="projectTypeOptions" option-value="num" option-label="name" show-clear :disabled="!editable" style="width:100%" />
      </div>
    </div>
    <div class="row">
      <div class="dsm-field quarter">
        <label for="projectStatus">Status <span style="color:red">*</span></label>
        <Dropdown id="projectStatus" v-model="displayed.projectStatusId" :options="projectStatusOptions" option-value="num" option-label="name" :disabled="!editable" :invalid="editable && touched && displayed.projectStatusId == null" style="width:100%" />
      </div>
      <div class="dsm-field quarter">
        <label for="projectStartDate">Start date</label>
        <InputText id="projectStartDate" v-model="displayed.startDate" type="date" :disabled="!editable" style="width:100%" />
      </div>
      <div class="dsm-field quarter">
        <label for="projectEndDate">End date</label>
        <InputText id="projectEndDate" v-model="displayed.endDate" type="date" :disabled="!editable" :invalid="datesBackwards" style="width:100%" />
      </div>
      <div class="quarter" />
    </div>
    <div class="row">
      <div class="dsm-field third">
        <label for="projectLead">Project lead</label>
        <Select input-id="projectLead" v-model="displayed.leadUser" :options="leadOptions(displayed.leadUser)" option-value="value" option-label="label" show-clear filter :disabled="!editable" placeholder="None" style="width:100%" />
      </div>
      <div class="dsm-field third">
        <label for="projectTechnicalLead">Technical lead</label>
        <Select input-id="projectTechnicalLead" v-model="displayed.technicalLeadUser" :options="leadOptions(displayed.technicalLeadUser)" option-value="value" option-label="label" show-clear filter :disabled="!editable" placeholder="None" style="width:100%" />
      </div>
      <div class="dsm-field third">
        <label for="projectPolicy">Application policy</label>
        <Select input-id="projectPolicy" v-model="policyId" :options="policies" option-value="id" option-label="name" show-clear :disabled="!editable" placeholder="None" style="width:100%" />
      </div>
    </div>
    <div v-if="hasConfigName || editable" class="row" style="align-items:center">
      <div class="dsm-field" v-show="hasConfigName" style="flex: 1 1 auto">
        <label for="projectConfigName">Config name</label>
        <InputText id="projectConfigName" v-model="displayed.configName" maxlength="200" :disabled="!editable" style="width:100%" @input="replaceSpaces" />
      </div>
      <div v-if="editable" style="display:flex; align-items:center; gap:6px; white-space:nowrap">
        <Checkbox v-model="authorised" input-id="projectAuthorised" :binary="true" />
        <label for="projectAuthorised">authorised?</label>
      </div>
    </div>
    <div v-if="project?.authorisedBy || project?.authorisedDate" class="row">
      <div class="dsm-field half">
        <label for="projectAuthorisedBy">Authorised by</label>
        <InputText id="projectAuthorisedBy" :model-value="formatAuthorisedBy(project?.authorisedBy)" disabled style="width:100%" />
      </div>
      <div class="dsm-field half">
        <label for="projectAuthorisedDate">Date authorised</label>
        <InputText id="projectAuthorisedDate" :model-value="formatDateTime(project?.authorisedDate)" disabled style="width:100%" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useToast } from 'primevue/usetoast'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import Dropdown from 'primevue/dropdown'
import Checkbox from 'primevue/checkbox'
import Select from 'primevue/select'
import {
  getApplicationPolicies,
  getProjectApplicationPolicy,
  getUserLabels,
  getUsers,
  setProjectApplicationPolicy,
  userLabel,
  type ApplicationPolicy,
} from '@/services/userManager'
import CasdoorService from '@/services/casdoor'
import * as projectService from '@/services/project.service'
import {
  businessCaseStatusOptions,
  consentModelOptions,
  deidentificationLevelOptions,
  formatAuthorisedBy,
  projectStatusOptions,
  projectTypeHasConfigName,
  projectTypeOptions,
  storageProtocolOptions,
} from '@/services/project.service'
import type { JsonProject } from '@/services/project.service'

const props = withDefaults(
  defineProps<{
    editable?: boolean
    project?: JsonProject | null
  }>(),
  { editable: true, project: null },
)

const emit = defineEmits<{
  projectSaved: [uuid: string, created: boolean]
}>()

const toast = useToast()
const touched = ref(false)
const authorised = ref(false)
const displayed = ref<Partial<JsonProject>>({})

function init() {
  // New projects start Active and "Audit only", as the NOT NULL columns need a value.
  displayed.value = props.project
    ? { ...props.project }
    : { name: '', projectStatusId: 0, storageProtocolId: 0 }
  authorised.value = !!(props.project?.authorisedBy && props.project?.authorisedDate)
  touched.value = false
}

init()
watch(() => props.project, init)

// ---- leads and application policy (User Manager)
const userOptions = ref<{ value: string; label: string }[]>([])
const policies = ref<ApplicationPolicy[]>([])
const policyId = ref<string | null>(null)
const loadedPolicyId = ref<string | null>(null)

async function loadUserManagerFields() {
  try {
    policies.value = await getApplicationPolicies()
    if (props.project?.uuid) {
      loadedPolicyId.value = await getProjectApplicationPolicy(props.project.uuid)
      policyId.value = loadedPolicyId.value
    }
    if (props.editable) {
      // Admins only: the full user list. The Casdoor user id is what is stored.
      userOptions.value = (await getUsers())
        .filter((u) => !!u.userId)
        .map((u) => ({ value: u.userId!, label: userLabel(u) }))
    } else {
      const ids = [props.project?.leadUser, props.project?.technicalLeadUser].filter((v): v is string => !!v)
      const labels = await getUserLabels(ids)
      userOptions.value = Object.entries(labels).map(([value, label]) => ({ value, label }))
    }
  } catch (err) {
    // The rest of the editor still works; leads then show as ids.
    console.error('Could not load users / application policies', err)
  }
}

/** The user options, plus the current value if no known user has it (a legacy id, or Casdoor unavailable). */
function leadOptions(current?: string | null) {
  if (!current || userOptions.value.some((o) => o.value === current)) return userOptions.value
  return [...userOptions.value, { value: current, label: `unknown user (${current})` }]
}

loadUserManagerFields()
watch(() => [props.project?.uuid, props.editable], loadUserManagerFields)

const hasConfigName = computed(() => projectTypeHasConfigName(displayed.value.projectTypeId))
const datesBackwards = computed(
  () => !!displayed.value.startDate && !!displayed.value.endDate && displayed.value.endDate < displayed.value.startDate,
)

function replaceSpaces() {
  if (displayed.value.configName) {
    displayed.value.configName = displayed.value.configName.replace(/\s/g, '_')
  }
}

function formatDateTime(value?: string | null): string {
  if (!value) return ''
  const d = new Date(value)
  return isNaN(d.getTime()) ? value : d.toLocaleString('en-GB')
}

function blankToUndefined(value?: string | null): string | undefined {
  const t = value?.trim()
  return t ? t : undefined
}

function errorText(err: any): string {
  const data = err?.response?.data
  if (err?.response?.status === 403) return 'Only DataSteward admins can edit projects.'
  return typeof data === 'string' && data ? data : 'The project could not be saved.'
}

/** Saves the project; returns true on success. The parent toggles edit mode / closes its dialog. */
async function saveProject(): Promise<boolean> {
  touched.value = true
  const p = displayed.value
  if (!p.name?.trim() || p.projectStatusId == null) {
    toast.add({ severity: 'error', summary: 'Please enter the required fields marked by *', life: 4000 })
    return false
  }
  if (datesBackwards.value) {
    toast.add({ severity: 'error', summary: 'End date must come after start date', life: 4000 })
    return false
  }

  // Only fields JsonProject knows (the API rejects unknown ones). Fields this editor doesn't show (leads,
  // security architecture/infrastructure, flow schedule, IP address) are sent back unchanged.
  const payload: Partial<JsonProject> = {
    uuid: props.project?.uuid,
    name: p.name.trim(),
    leadUser: p.leadUser || undefined,
    technicalLeadUser: p.technicalLeadUser || undefined,
    consentModelId: p.consentModelId ?? undefined,
    deidentificationLevel: p.deidentificationLevel ?? undefined,
    projectTypeId: p.projectTypeId ?? undefined,
    securityInfrastructureId: props.project?.securityInfrastructureId,
    ipAddress: props.project?.ipAddress,
    summary: blankToUndefined(p.summary),
    businessCase: props.project?.businessCase,
    businessCaseStatus: p.businessCaseStatus ?? undefined,
    objectives: blankToUndefined(p.objectives),
    securityArchitectureId: props.project?.securityArchitectureId,
    storageProtocolId: p.storageProtocolId ?? undefined,
    flowScheduleId: props.project?.flowScheduleId,
    projectStatusId: p.projectStatusId,
    startDate: p.startDate || undefined,
    endDate: p.endDate || undefined,
    configName: blankToUndefined(p.configName),
    // Only a flag for the API, which records the signed-in user and the time (or keeps the original ones).
    authorisedBy: authorised.value ? (props.project?.authorisedBy || CasdoorService.GetUserName() || 'current-user') : undefined,
    authorisedDate: authorised.value ? (props.project?.authorisedDate || new Date().toISOString().slice(0, 19)) : undefined,
  }

  try {
    const uuid = await projectService.saveProject(payload)
    const created = !props.project?.uuid
    const projectUuid = created ? uuid : props.project!.uuid
    if ((policyId.value ?? null) !== (loadedPolicyId.value ?? null)) {
      try {
        await setProjectApplicationPolicy(projectUuid, policyId.value)
        loadedPolicyId.value = policyId.value
      } catch (err) {
        console.error('Failed to save the application policy', err)
        toast.add({ severity: 'error', summary: 'The project was saved but its application policy was not', life: 6000 })
      }
    }
    toast.add({ severity: 'success', summary: created ? 'Project created' : 'Project saved', life: 3000 })
    emit('projectSaved', created ? uuid : props.project!.uuid, created)
    return true
  } catch (err) {
    console.error('Failed to save project', err)
    toast.add({ severity: 'error', summary: errorText(err), life: 5000 })
    return false
  }
}

function cancelEdits() {
  init()
  policyId.value = loadedPolicyId.value
}

defineExpose({ saveProject, cancelEdits })
</script>

<style scoped>
.third {
  flex: 1 1 0;
  min-width: 0;
}
.project-editor {
  display: flex;
  flex-direction: column;
  width: 100%;
  gap: 12px;
  padding-top: 12px;
}
.row {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  gap: 12px;
  width: 100%;
}
.half {
  flex: 1 1 280px;
}
.quarter {
  flex: 1 1 180px;
}
</style>
