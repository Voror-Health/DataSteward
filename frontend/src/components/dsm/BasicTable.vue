<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Additionals/BasicTable.vue (the Purposes / Benefits tabs). With canEdit: add a
  purpose (title + detail), click a title to edit it, tick rows and remove them. The parent page saves the whole new
  list (POST /dpa or /dsa updateMappings with `purposes` / `benefits`).
-->
<template>
  <div style="display: flex; flex-direction: column">
    <div v-if="canEdit" class="dsm-table-header">
      <Button @click="openNew" icon="fa-solid fa-plus" :aria-label="`Add ${dataType}`" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%" />
      <Button v-if="selectedData.length > 0" @click="showConfirmation = true" icon="fa-solid fa-trash" :aria-label="`Remove selected ${dataType}s`" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" :value="data" data-key="uuid" v-model:selection="selectedData">
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="title" sortable header="Title" style="width: 40%">
        <template #body="{ data: row }">
          <Button v-if="canEdit" class="clickableColumn" text @click="openEdit(row)">{{ row.title }}</Button>
          <span v-else>{{ row.title }}</span>
        </template>
      </Column>
      <Column field="detail" sortable header="Detail" style="width: 60%" />
    </DataTable>
  </div>

  <Dialog v-model:visible="showDialog" modal :closable="true" :header="(editing ? 'Edit ' : 'Add ') + dataType" class="dsm-fixed-dialog">
    <div class="dsm-editor-grid" style="grid-template-columns: 1fr">
      <div class="dsm-field">
        <label for="purposeTitle">Title <span class="req">*</span> <small>(at most 50 characters)</small></label>
        <InputText id="purposeTitle" v-model="form.title" maxlength="50" :invalid="touched && !form.title.trim()" />
      </div>
      <div class="dsm-field">
        <label for="purposeDetail">Detail</label>
        <Textarea id="purposeDetail" v-model="form.detail" rows="9" auto-resize />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="showDialog = false" />
      <Button :label="`Save ${dataType}`" @click="save" />
    </template>
  </Dialog>

  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} {{ dataType }}{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="remove" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import InputText from 'primevue/inputtext'
import Textarea from 'primevue/textarea'
import { useToast } from 'primevue/usetoast'
import type { JsonPurpose } from '@/services/dsa.service'

const props = withDefaults(
  defineProps<{
    data: JsonPurpose[]
    /** "purpose" or "benefit", for labels. */
    dataType?: string
    canEdit?: boolean
  }>(),
  { dataType: 'item', canEdit: false },
)

/** Each event carries the whole new list for the parent to save. */
const emit = defineEmits<{ changed: [list: JsonPurpose[], summary: string] }>()

const toast = useToast()
const selectedData = ref<JsonPurpose[]>([])
const showDialog = ref(false)
const showConfirmation = ref(false)
const touched = ref(false)
const editing = ref<JsonPurpose | null>(null)
const form = ref({ title: '', detail: '' })

function openNew() {
  editing.value = null
  form.value = { title: '', detail: '' }
  touched.value = false
  showDialog.value = true
}

function openEdit(row: JsonPurpose) {
  editing.value = row
  form.value = { title: row.title ?? '', detail: row.detail ?? '' }
  touched.value = false
  showDialog.value = true
}

function save() {
  touched.value = true
  const title = form.value.title.trim()
  if (!title) {
    toast.add({ severity: 'error', summary: 'Please enter the required fields marked by *', life: 4000 })
    return
  }
  const entry = { title, detail: form.value.detail.trim() }
  if (editing.value) {
    const uuid = editing.value.uuid
    emit('changed', props.data.map((p) => (p.uuid === uuid ? { ...p, ...entry } : p)), `${props.dataType} updated`)
  } else {
    // No uuid: the server creates the purpose row.
    emit('changed', [...props.data, { ...entry } as JsonPurpose], `${props.dataType} added`)
  }
  showDialog.value = false
}

function remove() {
  const gone = new Set(selectedData.value.map((p) => p.uuid))
  emit('changed', props.data.filter((p) => !gone.has(p.uuid)), `${gone.size} ${props.dataType}(s) removed`)
  selectedData.value = []
  showConfirmation.value = false
}
</script>

<style scoped>
.dsm-table-header {
  display: flex;
  flex: 0 0 auto;
  margin-bottom: 0.5rem;
}
</style>
