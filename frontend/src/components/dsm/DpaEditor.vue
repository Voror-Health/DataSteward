<!--
  Details form for a data processing agreement, shown at the top of DpaDetail. Port of the original DataSharingManager
  Vue3 Components/DPA/DataProcessingAgreementEditor.vue (edit mode only: new DPAs are added from DpaTable).
  Saving is POST /dpa with the uuid; as legacy, an empty start or end date keeps the stored one.
-->
<template>
  <div class="dsm-editor-grid">
    <div class="dsm-field span-2">
      <label for="dpaEditName">Name <span class="req">*</span></label>
      <InputText id="dpaEditName" v-model="displayed.name" :disabled="!editable" :invalid="editable && touched && !displayed.name?.trim()" />
    </div>
    <div class="dsm-field span-2">
      <label for="dpaEditDescription">Description</label>
      <InputText id="dpaEditDescription" v-model="displayed.description" :disabled="!editable" />
    </div>
    <div class="dsm-field">
      <label for="dpaEditStatus">Status <span class="req">*</span></label>
      <Dropdown input-id="dpaEditStatus" v-model="displayed.dsaStatusId" :options="agreementStatusOptions" option-value="num" option-label="name" :disabled="!editable" :invalid="editable && touched && displayed.dsaStatusId == null" />
    </div>
    <div class="dsm-field">
      <label for="dpaEditProcessor">Data processor</label>
      <InputText id="dpaEditProcessor" model-value="Discovery" disabled />
    </div>
    <div class="dsm-field">
      <label for="dpaEditStartDate">Start date</label>
      <InputText id="dpaEditStartDate" v-model="displayed.startDate" type="date" :disabled="!editable" />
    </div>
    <div class="dsm-field">
      <label for="dpaEditEndDate">End date</label>
      <InputText id="dpaEditEndDate" v-model="displayed.endDate" type="date" :disabled="!editable" :invalid="datesBackwards" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import InputText from 'primevue/inputtext'
import Dropdown from 'primevue/dropdown'
import { useToast } from 'primevue/usetoast'
import * as dpaService from '@/services/dpa.service'
import type { JsonDPA } from '@/services/dpa.service'
import { agreementStatusOptions } from '@/services/dsa.service'
import { writeErrorDetail } from '@/services/admin'

const props = withDefaults(defineProps<{ dpa: JsonDPA; editable?: boolean }>(), { editable: false })
const emit = defineEmits<{ dpaUpdated: [] }>()
const toast = useToast()

const displayed = ref<JsonDPA>({ ...props.dpa })
const touched = ref(false)

watch(
  () => props.dpa,
  (val) => {
    displayed.value = { ...val }
    touched.value = false
  },
)

const datesBackwards = computed(
  () => !!displayed.value.startDate && !!displayed.value.endDate && displayed.value.endDate < displayed.value.startDate,
)

async function saveDpa(): Promise<boolean> {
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
    await dpaService.updateDpa({
      ...props.dpa,
      ...displayed.value,
      name,
      description: displayed.value.description?.trim() || undefined,
      startDate: displayed.value.startDate || undefined,
      endDate: displayed.value.endDate || undefined,
    })
    emit('dpaUpdated')
    return true
  } catch (err) {
    console.error('Failed to save DPA', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'processing agreements'), life: 5000 })
    return false
  }
}

function cancelEdits() {
  displayed.value = { ...props.dpa }
  touched.value = false
}

defineExpose({ saveDpa, cancelEdits })
</script>
