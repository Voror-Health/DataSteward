<!--
  Details form for a data sharing agreement, shown at the top of DsaDetail. Port of the original DataSharingManager
  Vue3 Components/DSA/DataSharingAgreementEditor.vue (edit mode only: new DSAs are added from DsaTable).
  Saving is POST /dsa with the uuid; as legacy, an empty start or end date keeps the stored one.
-->
<template>
  <div class="dsm-editor-grid">
    <div class="dsm-field span-2">
      <label for="dsaEditName">Name <span class="req">*</span></label>
      <InputText id="dsaEditName" v-model="displayed.name" :disabled="!editable" :invalid="editable && touched && !displayed.name?.trim()" />
    </div>
    <div class="dsm-field span-2">
      <label for="dsaEditDescription">Description</label>
      <InputText id="dsaEditDescription" v-model="displayed.description" :disabled="!editable" />
    </div>
    <div class="dsm-field">
      <label for="dsaEditStatus">Status <span class="req">*</span></label>
      <Dropdown input-id="dsaEditStatus" v-model="displayed.dsaStatusId" :options="agreementStatusOptions" option-value="num" option-label="name" :disabled="!editable" :invalid="editable && touched && displayed.dsaStatusId == null" />
    </div>
    <div class="dsm-field">
      <label for="dsaEditConsent">Consent model</label>
      <Dropdown input-id="dsaEditConsent" v-model="displayed.consentModelId" :options="consentModelOptions" option-value="num" option-label="name" :disabled="!editable" />
    </div>
    <div class="dsm-field">
      <label for="dsaEditStartDate">Start date</label>
      <InputText id="dsaEditStartDate" v-model="displayed.startDate" type="date" :disabled="!editable" />
    </div>
    <div class="dsm-field">
      <label for="dsaEditEndDate">End date</label>
      <InputText id="dsaEditEndDate" v-model="displayed.endDate" type="date" :disabled="!editable" :invalid="datesBackwards" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import InputText from 'primevue/inputtext'
import Dropdown from 'primevue/dropdown'
import { useToast } from 'primevue/usetoast'
import * as dsaService from '@/services/dsa.service'
import type { JsonDSA } from '@/services/dsa.service'
import { agreementStatusOptions } from '@/services/dsa.service'
import { consentModelOptions } from '@/services/project.service'
import { writeErrorDetail } from '@/services/admin'

const props = withDefaults(defineProps<{ dsa: JsonDSA; editable?: boolean }>(), { editable: false })
const emit = defineEmits<{ dsaUpdated: [] }>()
const toast = useToast()

const displayed = ref<JsonDSA>({ ...props.dsa })
const touched = ref(false)

watch(
  () => props.dsa,
  (val) => {
    displayed.value = { ...val }
    touched.value = false
  },
)

const datesBackwards = computed(
  () => !!displayed.value.startDate && !!displayed.value.endDate && displayed.value.endDate < displayed.value.startDate,
)

async function saveDsa(): Promise<boolean> {
  touched.value = true
  const name = displayed.value.name?.trim()
  if (!name || displayed.value.dsaStatusId == null) {
    toast.add({ severity: 'error', summary: 'Please enter the required fields marked by *', life: 4000 })
    return false
  }
  if (datesBackwards.value) {
    toast.add({ severity: 'error', summary: 'The end date is before the start date', life: 4000 })
    return false
  }
  try {
    await dsaService.updateDsa({
      ...props.dsa,
      ...displayed.value,
      name,
      description: displayed.value.description?.trim() || undefined,
      startDate: displayed.value.startDate || undefined,
      endDate: displayed.value.endDate || undefined,
    })
    emit('dsaUpdated')
    return true
  } catch (err) {
    console.error('Failed to save DSA', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'sharing agreements'), life: 5000 })
    return false
  }
}

function cancelEdits() {
  displayed.value = { ...props.dsa }
  touched.value = false
}

defineExpose({ saveDsa, cancelEdits })
</script>
