<!--
  Delete button for a main list (DPAs, DSAs, projects, cohorts, data sets, regions), as the original DSM tables'
  "Delete" (admins only; tick rows first). Asks for confirmation, calls DELETE /<kind>?uuids=… and emits `deleted`.
-->
<template>
  <span :title="selected.length === 0 ? `Select ${plural} to delete` : `Delete selected ${plural}`" style="margin-left: 6px">
    <Button
      @click="showConfirmation = true"
      :disabled="selected.length === 0"
      icon="fa-solid fa-trash"
      :aria-label="`Delete selected ${plural}`"
      text
      style="width: 32px; height: 32px; border-radius: 50%"
    />
  </span>
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm delete" class="dialog-confirmation">
    <div>
      Are you sure you want to permanently delete {{ selected.length }} {{ selected.length === 1 ? singular : plural }}?
      Their links to other items are removed too. This cannot be undone.
    </div>
    <template #footer>
      <div style="float: right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Delete" :loading="deleting" @click="confirmDelete" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import { useToast } from 'primevue/usetoast'
import { deleteItems, type ItemKind } from '@/services/writes'
import { writeErrorDetail } from '@/services/admin'

const props = defineProps<{
  selected: { uuid: string }[]
  kind: ItemKind
  singular: string
  plural: string
}>()
const emit = defineEmits<{ deleted: [] }>()
const toast = useToast()
const showConfirmation = ref(false)
const deleting = ref(false)

async function confirmDelete() {
  const uuids = props.selected.map((s) => s.uuid)
  deleting.value = true
  try {
    await deleteItems(props.kind, uuids)
    toast.add({ severity: 'success', summary: 'Deleted', detail: `${uuids.length} ${uuids.length === 1 ? props.singular : props.plural} deleted.`, life: 3000 })
    showConfirmation.value = false
    emit('deleted')
  } catch (err) {
    console.error(`Failed to delete ${props.plural}`, err)
    toast.add({ severity: 'error', summary: 'Not deleted', detail: writeErrorDetail(err, props.plural), life: 5000 })
  } finally {
    deleting.value = false
  }
}
</script>
