<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Additionals/DocumentTable.vue. Click a filename to download it (`fileData` is the data:
  URL the original stored). With canEdit: upload a document (read in the browser as a data: URL, then POST
  /<kind>/addDocument) and tick rows to remove them (the parent saves the remaining list via updateMappings).
-->
<template>
  <div style="display: flex; flex-direction: column; height: 100%; overflow: hidden">
    <div v-if="canEdit" class="dsm-table-header">
      <Button @click="openUpload" icon="fa-solid fa-plus" aria-label="Upload document" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%" />
      <Button v-if="selectedData.length > 0" @click="showConfirmation = true" icon="fa-solid fa-trash" aria-label="Remove selected documents" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable
      scrollable
      scroll-height="flex"
      style="flex: 1 1 auto; min-height: 0"
      paginator
      :rows="5"
      :rows-per-page-options="[5, 10, 20, 50]"
      :value="data"
      data-key="uuid"
      v-model:selection="selectedData"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="filename" sortable header="Filename" style="width: 60%">
        <template #body="{ data: doc }">
          <Button class="clickableColumn" text @click="downloadFile(doc)">{{ doc.filename }}</Button>
        </template>
      </Column>
      <Column field="title" sortable header="Title" style="width: 40%" />
    </DataTable>
  </div>

  <Dialog v-model:visible="showUpload" modal :closable="true" header="Upload document" class="dsm-fixed-dialog">
    <div class="dsm-editor-grid" style="grid-template-columns: 1fr">
      <div class="dsm-field">
        <label for="docFile">File <span class="req">*</span> <small>(at most {{ maxMb }} MB)</small></label>
        <input id="docFile" ref="fileInput" type="file" @change="onFile" />
      </div>
      <div class="dsm-field">
        <label for="docTitle">Title</label>
        <InputText id="docTitle" v-model="title" maxlength="200" placeholder="Defaults to the filename" />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="showUpload = false" />
      <Button label="Upload" :disabled="!file" :loading="uploading" @click="upload" />
    </template>
  </Dialog>

  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} document{{ selectedData.length > 1 ? 's' : '' }}?</div>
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
import { useToast } from 'primevue/usetoast'
import type { JsonDocumentation } from '@/services/dsa.service'
import { MAX_DOCUMENT_BYTES } from '@/services/writes'

const props = withDefaults(defineProps<{ data: JsonDocumentation[]; canEdit?: boolean }>(), { canEdit: false })

const emit = defineEmits<{
  /** A file to attach; the parent posts it and calls `done` (true when saved). */
  addDocument: [doc: { filename: string; title?: string; fileData: string }, done: (ok: boolean) => void]
  /** The documents to keep (the rest are unlinked). */
  removeDocuments: [keep: JsonDocumentation[], removed: number]
}>()

const toast = useToast()
const maxMb = Math.round(MAX_DOCUMENT_BYTES / 1_000_000)
const selectedData = ref<JsonDocumentation[]>([])
const showUpload = ref(false)
const showConfirmation = ref(false)
const uploading = ref(false)
const file = ref<File | null>(null)
const title = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

function downloadFile(doc: JsonDocumentation) {
  if (!doc.fileData) return
  const link = document.createElement('a')
  link.href = doc.fileData
  link.download = doc.filename ?? 'document'
  link.click()
}

function openUpload() {
  file.value = null
  title.value = ''
  if (fileInput.value) fileInput.value.value = ''
  showUpload.value = true
}

function onFile(e: Event) {
  const f = (e.target as HTMLInputElement).files?.[0] ?? null
  if (f && f.size > MAX_DOCUMENT_BYTES) {
    toast.add({ severity: 'error', summary: 'File too large', detail: `${f.name} is over ${maxMb} MB.`, life: 5000 })
    file.value = null
    return
  }
  file.value = f
}

function readAsDataUrl(f: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(reader.result as string)
    reader.onerror = () => reject(reader.error)
    reader.readAsDataURL(f)
  })
}

async function upload() {
  if (!file.value) return
  uploading.value = true
  try {
    const fileData = await readAsDataUrl(file.value)
    const doc = { filename: file.value.name, title: title.value.trim() || undefined, fileData }
    await new Promise<void>((resolve) =>
      emit('addDocument', doc, (ok) => {
        if (ok) showUpload.value = false
        resolve()
      }),
    )
  } catch (err) {
    console.error('Could not read the file', err)
    toast.add({ severity: 'error', summary: 'Could not read the file', life: 5000 })
  } finally {
    uploading.value = false
  }
}

function remove() {
  const gone = new Set(selectedData.value.map((d) => d.uuid))
  emit('removeDocuments', props.data.filter((d) => !gone.has(d.uuid)), gone.size)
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
