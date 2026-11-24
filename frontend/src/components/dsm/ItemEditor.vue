<!--
  Details form for a cohort, a data set or a region, shown at the top of its detail page. Port of the original
  DataSharingManager Vue3 CohortEditor.vue / DataSetEditor.vue (name, description, technical definition) and
  RegionEditor.vue (name, description). Saving is POST /<kind> with the uuid; other fields (a cohort's consent model)
  are sent back unchanged.
-->
<template>
  <div class="dsm-editor-grid">
    <div class="dsm-field span-2">
      <label :for="`${kind}EditName`">Name <span class="req">*</span></label>
      <InputText :id="`${kind}EditName`" v-model="displayed.name" maxlength="100" :disabled="!editable" :invalid="editable && touched && !displayed.name?.trim()" />
    </div>
    <div class="dsm-field span-2">
      <label :for="`${kind}EditDescription`">Description</label>
      <InputText :id="`${kind}EditDescription`" v-model="displayed.description" :disabled="!editable" />
    </div>
    <div v-if="technical" class="dsm-field span-full">
      <label :for="`${kind}EditTechnical`">Technical definition</label>
      <Textarea :id="`${kind}EditTechnical`" v-model="displayed.technicalDefinition" rows="4" auto-resize :disabled="!editable" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import { useToast } from 'primevue/usetoast'
import { saveItem } from '@/services/writes'
import { writeErrorDetail } from '@/services/admin'

interface Item {
  uuid: string
  name: string
  description?: string
  technicalDefinition?: string
}

const props = withDefaults(
  defineProps<{ item: Item; kind: 'cohort' | 'dataSet' | 'region'; label: string; editable?: boolean; technical?: boolean }>(),
  { editable: false, technical: true },
)
const emit = defineEmits<{ itemUpdated: [] }>()
const toast = useToast()

const displayed = ref<Item>({ ...props.item })
const touched = ref(false)

watch(
  () => props.item,
  (val) => {
    displayed.value = { ...val }
    touched.value = false
  },
)

async function save(): Promise<boolean> {
  touched.value = true
  const name = displayed.value.name?.trim()
  if (!name) {
    toast.add({ severity: 'error', summary: 'Please enter the required fields marked by *', life: 4000 })
    return false
  }
  try {
    await saveItem(props.kind, {
      ...props.item,
      ...displayed.value,
      name,
      description: displayed.value.description?.trim() || undefined,
      ...(props.technical ? { technicalDefinition: displayed.value.technicalDefinition?.trim() || undefined } : {}),
    })
    emit('itemUpdated')
    return true
  } catch (err) {
    console.error(`Failed to save ${props.label}`, err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, `${props.label}s`), life: 5000 })
    return false
  }
}

function cancelEdits() {
  displayed.value = { ...props.item }
  touched.value = false
}

defineExpose({ save, cancelEdits })
</script>
