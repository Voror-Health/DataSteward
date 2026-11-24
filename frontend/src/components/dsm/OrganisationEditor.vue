<!-- Organisation editor form for creating/editing organisations. -->
<template>
  <!-- Fixed labels above each field: floating labels overlapped the browser's own dd/mm/yyyy date placeholder. -->
  <div class="org-editor">
    <div class="org-field">
      <label for="orgName">Organisation Name <span class="req">*</span></label>
      <InputText id="orgName" v-model="displayedOrg.name" :disabled="!editable" :invalid="!displayedOrg.name && nameTouched" />
    </div>
    <div class="org-field">
      <label for="orgOdsCode">ODS Code</label>
      <InputText id="orgOdsCode" v-model="displayedOrg.odsCode" :disabled="!editable" />
    </div>
    <div class="org-field">
      <label for="orgIcoCode">ICO Code</label>
      <InputText id="orgIcoCode" v-model="displayedOrg.icoCode" :disabled="!editable" />
    </div>
    <div class="org-field">
      <label for="orgAltName">Alternative Name</label>
      <InputText id="orgAltName" v-model="displayedOrg.alternativeName" :disabled="!editable" />
    </div>
    <div class="org-field">
      <label for="orgType">Organisation Type <span class="req">*</span></label>
      <Dropdown input-id="orgType" v-model="displayedOrg.type" :options="orgTypeOptions" option-value="id" option-label="organisationType" placeholder="Select a type" :disabled="!editable" :invalid="!hasType && typeTouched" />
    </div>
    <div class="org-field">
      <label for="orgIgStatus">IG Toolkit Status</label>
      <InputText id="orgIgStatus" v-model="displayedOrg.igToolkitStatus" :disabled="!editable" />
    </div>
    <div class="org-field">
      <label for="orgRegDate">Date of Registration</label>
      <InputText id="orgRegDate" v-model="displayedOrg.dateOfRegistration" type="date" :disabled="!editable" />
    </div>
    <div class="org-field">
      <label for="orgRegPerson">Registration Person</label>
      <InputText id="orgRegPerson" v-model="displayedOrg.registrationPerson" :disabled="!editable" />
    </div>
  </div>
</template>

<style scoped>
.org-editor {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  padding: 8px 0;
}
.org-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.org-field label {
  font-weight: 600;
  font-size: 0.875rem;
}
.org-field > :not(label) {
  width: 100%;
}
.req {
  color: red;
}
@media (max-width: 600px) {
  .org-editor {
    grid-template-columns: 1fr;
  }
}
</style>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import InputText from 'primevue/inputtext'
import Dropdown from 'primevue/dropdown'
import { useToast } from 'primevue/usetoast'
import * as orgService from '@/services/organisation.service'
import type { JsonOrganisation, OrganisationType } from '@/services/organisation.service'
import { writeErrorDetail } from '@/services/admin'

const toast = useToast()

const props = withDefaults(
  defineProps<{
    editable?: boolean
    organisation?: {
      uuid?: string
      name: string
      type?: number
      alternativeName?: string
      odsCode?: string
      icoCode?: string
      igToolkitStatus?: string
      dateOfRegistration?: string
      registrationPerson?: string
      evidenceOfRegistration?: string
      isService?: string
      active?: boolean
    }
  }>(),
  {
    editable: true,
    organisation: () => ({ name: '', type: undefined }),
  },
)

const emit = defineEmits<{
  organisationUpdated: []
  organisationCreated: [uuid: string]
}>()

const nameTouched = ref(false)
const typeTouched = ref(false)
const displayedOrg = ref({ ...props.organisation })
const orgTypeOptions = ref<OrganisationType[]>([])
// Type ids start at 0 (GP Practice), so test for null/undefined rather than falsiness.
const hasType = computed(() => displayedOrg.value.type !== undefined && displayedOrg.value.type !== null)

watch(
  () => props.organisation,
  (val) => {
    displayedOrg.value = { ...val }
  },
)

// Load organisation types on mount
orgService.getOrganisationTypes().then((types) => {
  orgTypeOptions.value = types
}).catch(() => {
  // Ignore error
})

async function saveOrganisation(): Promise<boolean> {
  if (!displayedOrg.value.name || !displayedOrg.value.name.trim()) {
    nameTouched.value = true
  }
  if (!hasType.value) {
    typeTouched.value = true
  }
  if (!displayedOrg.value.name || !displayedOrg.value.name.trim() || !hasType.value) {
    return false
  }

  try {
    const payload = {
      name: displayedOrg.value.name.trim(),
      type: displayedOrg.value.type as number,
      alternativeName: displayedOrg.value.alternativeName?.trim() || undefined,
      odsCode: displayedOrg.value.odsCode?.trim() || undefined,
      icoCode: displayedOrg.value.icoCode?.trim() || undefined,
      igToolkitStatus: displayedOrg.value.igToolkitStatus?.trim() || undefined,
      dateOfRegistration: displayedOrg.value.dateOfRegistration || undefined,
      registrationPerson: displayedOrg.value.registrationPerson?.trim() || undefined,
      evidenceOfRegistration: displayedOrg.value.evidenceOfRegistration?.trim() || undefined,
      isService: displayedOrg.value.isService || '0',
    }

    if (displayedOrg.value.uuid) {
      // Update mode: POST /organisation with the uuid replaces every core column, so start from the organisation
      // as loaded (active, bulk flags, system supplier fields this form doesn't show) and overlay the form's fields.
      await orgService.updateOrganisation({
        ...(props.organisation as JsonOrganisation),
        ...payload,
        uuid: displayedOrg.value.uuid,
        isService: props.organisation?.isService ?? payload.isService,
      })
      emit('organisationUpdated')
    } else {
      // Create mode
      const uuid = await orgService.addOrganisation({ ...payload, active: true })
      emit('organisationCreated', uuid)
    }
    return true
  } catch (err) {
    console.error('Failed to save organisation', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'organisations'), life: 5000 })
    return false
  }
}

function cancelEdits() {
  displayedOrg.value = { ...props.organisation }
}

defineExpose({ saveOrganisation, cancelEdits })
</script>
