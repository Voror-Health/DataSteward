<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Dataset/DataSetTable.vue.
  `subset` mode includes add/remove dialogs for linking datasets.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openNewDialog" icon="fa-solid fa-plus" aria-label="Add data set" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="dataSet" singular="data set" plural="data sets" @deleted="onDeleted" />
      </div>
    </div>
    <div v-if="subset" class="dsm-table-header">
      <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="canEdit && selectedData.length > 0" @click="openConfirmation" icon="fa-solid fa-trash" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable
      :scrollable="!subset"
      :scroll-height="subset ? undefined : 'flex'"
      :style="subset ? '' : 'flex: 1 1 auto; min-height: 0;'"
      paginator
      :rows="subset ? 5 : 20"
      :rows-per-page-options="[5, 10, 20, 50]"
      v-model:filters="filters"
      :global-filter-fields="['name']"
      v-model:expanded-rows="expandedData"
      v-model:selection="selectedData"
      :value="dataSets"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openDataSet(data.uuid)">{{ data.name }}</Button>
        </template>
      </Column>
      <Column expander />
      <template #expansion="{ data }">
        <div style="display: flex">
          <div style="display: inline; padding-right: 10%">
            <p>Description: <b>{{ data.description }}</b></p>
          </div>
        </div>
      </template>
    </DataTable>
  </div>

  <!-- Add DataSet Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" header="Add data set(s)" class="dsm-fixed-dialog">
    <div>
      <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
      <DataTable
        paginator
        :rows="5"
        :rows-per-page-options="[5, 10, 20, 50]"
        v-model:selection="selectedSubset"
        v-model:filters="subsetFilters"
        :global-filter-fields="['name']"
        :value="allDataSets"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 90%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openDataSet(data.uuid)">{{ data.name }}</Button>
          </template>
        </Column>
        <Column expander />
        <template #expansion="{ data }">
          <div style="display:flex">
            <div style="display:inline; padding-right:10%">
              <p>Description: <b>{{ data.description }}</b></p>
            </div>
          </div>
        </template>
      </DataTable>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="cancelAdd" />
      <Button label="Add data set(s)" :disabled="selectedSubset.length === 0" @click="addDataSetsToSubset" />
    </template>
  </Dialog>

  <!-- New data set (main list; original Data setEditor fields) -->
  <Dialog v-if="!subset" v-model:visible="showNewDialog" modal :closable="true" header="Add data set" class="dsm-fixed-dialog">
    <div class="dsm-editor-grid" style="grid-template-columns: 1fr">
      <div class="dsm-field">
        <label for="dataSetNewName">Name <span class="req">*</span></label>
        <InputText id="dataSetNewName" v-model="newItem.name" maxlength="100" :invalid="newTouched && !newItem.name.trim()" />
      </div>
      <div class="dsm-field">
        <label for="dataSetNewDescription">Description</label>
        <InputText id="dataSetNewDescription" v-model="newItem.description" />
      </div>
      <div class="dsm-field">
        <label for="dataSetNewTechnical">Technical definition</label>
        <Textarea id="dataSetNewTechnical" v-model="newItem.technicalDefinition" rows="6" auto-resize />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="showNewDialog = false" />
      <Button label="Save data set" :loading="savingNew" @click="saveNew" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} data set{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeDataSets" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import InputText from 'primevue/inputtext'
import Dialog from 'primevue/dialog'
import Textarea from 'primevue/textarea'
import { useToast } from 'primevue/usetoast'
import { saveItem } from '@/services/writes'
import { writeErrorDetail } from '@/services/admin'
import { FilterMatchMode } from '@primevue/core/api'
import ListDeleteButton from '@/components/dsm/ListDeleteButton.vue'
import type { JsonDataSet } from '@/services/dataset.service'
import * as dataSetService from '@/services/dataset.service'

const props = withDefaults(
  defineProps<{
    dataSets: JsonDataSet[]
    subset?: boolean
    /** Show the add/remove buttons (false for users who may not edit). */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addDataSets: [dataSets: JsonDataSet[]]
  removeDataSets: [uuids: string[]]
}>()

const router = useRouter()
const toast = useToast()
const expandedData = ref<JsonDataSet[]>([])
const selectedData = ref<JsonDataSet[]>([])
const selectedSubset = ref<JsonDataSet[]>([])
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const allDataSets = ref<JsonDataSet[]>([])

function openDataSet(uuid: string) {
  router.push({ name: 'DataSetDetails', params: { uuid } })
}

async function openAddDialog() {
  allDataSets.value = await dataSetService.getAllDataSets()
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  selectedSubset.value = []
}

function addDataSetsToSubset() {
  emit('addDataSets', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeDataSets() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeDataSets', uuids)
  selectedData.value = []
}
/** After a main-list delete: clear the ticks and let the page reload the list. */
function onDeleted() {
  selectedData.value = []
  emit('reload')
}
// ---- main list: add a new data set (POST /dataSet) and go to it
const showNewDialog = ref(false)
const newTouched = ref(false)
const savingNew = ref(false)
const newItem = ref({ name: '', description: '', technicalDefinition: '' })

function openNewDialog() {
  newItem.value = { name: '', description: '', technicalDefinition: '' }
  newTouched.value = false
  showNewDialog.value = true
}

async function saveNew() {
  newTouched.value = true
  const name = newItem.value.name.trim()
  if (!name) {
    toast.add({ severity: 'error', summary: 'Please enter the required fields marked by *', life: 4000 })
    return
  }
  savingNew.value = true
  try {
    const uuid = await saveItem('dataSet', {
      name,
      description: newItem.value.description.trim() || undefined,
      technicalDefinition: newItem.value.technicalDefinition.trim() || undefined,
    })
    showNewDialog.value = false
    toast.add({ severity: 'success', summary: 'Added', detail: `"${name}" has been added.`, life: 3000 })
    emit('reload')
    router.push({ name: 'DataSetDetails', params: { uuid } })
  } catch (err) {
    console.error('Failed to add data set', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'data sets'), life: 5000 })
  } finally {
    savingNew.value = false
  }
}
</script>

<style scoped>
.dsm-table-header {
  display: flex;
  flex: 0 0 auto;
  margin-bottom: 0.5rem;
}
</style>
