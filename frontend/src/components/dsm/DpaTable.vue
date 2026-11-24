<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/DPA/DataProcessingAgreementTable.vue.
  `subset` mode includes add/remove dialogs for linking DPAs.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" :aria-label="'Add processing agreement'" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="dpa" singular="processing agreement" plural="processing agreements" @deleted="onDeleted" />
      </div>
    </div>
    <div v-if="subset && canEdit" class="dsm-table-header">
      <Button @click="openAddDialog" icon="fa-solid fa-plus" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="selectedData.length > 0" @click="openConfirmation" icon="fa-solid fa-trash" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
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
      :value="dpas"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openDpa(data.uuid)">{{ data.name }}</Button>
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

  <!-- Add DPA Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" :header="subset ? 'Add processing agreement(s)' : 'Add processing agreement'" class="dsm-fixed-dialog">
    <div v-if="!subset" style="display:flex; flex-direction:column; gap: 8px; padding: 8px 0">
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="dpaName">Name <span style="color:red">*</span></label>
          <InputText id="dpaName" v-model="newDpa.name" :invalid="!newDpa.name && nameTouched" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="dpaDescription">Description</label>
          <InputText id="dpaDescription" v-model="newDpa.description" style="width:100%" />
        </div>
      </div>
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="dpaStatus">Status <span style="color:red">*</span></label>
          <Dropdown id="dpaStatus" v-model="newDpa.dsaStatusId" :options="statusOptions" option-value="num" option-label="name" :invalid="newDpa.dsaStatusId == null && statusTouched" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="dpaProcessor">Data processor</label>
          <InputText id="dpaProcessor" model-value="Discovery" disabled style="width:100%" />
        </div>
      </div>
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="dpaStartDate">Start date</label>
          <InputText id="dpaStartDate" v-model="newDpa.startDate" type="date" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="dpaEndDate">End date</label>
          <InputText id="dpaEndDate" v-model="newDpa.endDate" type="date" style="width:100%" />
        </div>
      </div>
    </div>
    <div v-if="subset">
      <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
      <DataTable
        paginator
        :rows="5"
        :rows-per-page-options="[5, 10, 20, 50]"
        v-model:selection="selectedSubset"
        v-model:filters="subsetFilters"
        :global-filter-fields="['name']"
        :value="allDpas"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 90%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openDpa(data.uuid)">{{ data.name }}</Button>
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
      <Button v-if="!subset" label="Save DPA" :disabled="!newDpa.name || newDpa.dsaStatusId == null" @click="saveDpa" />
      <Button v-else label="Add agreement(s)" :disabled="selectedSubset.length === 0" @click="addDpasToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} processing agreement{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeDpas" />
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
import Dropdown from 'primevue/dropdown'
import { FilterMatchMode } from '@primevue/core/api'
import ListDeleteButton from '@/components/dsm/ListDeleteButton.vue'
import { useToast } from 'primevue/usetoast'
import type { JsonDPA } from '@/services/dpa.service'
import * as dpaService from '@/services/dpa.service'

const props = withDefaults(
  defineProps<{
    dpas: JsonDPA[]
    subset?: boolean
    /** Show add / remove in subset mode. Off for non-admins where the parent page's writes are admin-only. */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addDpas: [dpas: JsonDPA[]]
  removeDpas: [uuids: string[]]
}>()

const router = useRouter()
const toast = useToast()
const expandedData = ref<JsonDPA[]>([])
const selectedData = ref<JsonDPA[]>([])
const selectedSubset = ref<JsonDPA[]>([])
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const nameTouched = ref(false)
const statusTouched = ref(false)
const allDpas = ref<JsonDPA[]>([])

const statusOptions = [
  { num: 0, name: 'Active' },
  { num: 1, name: 'Inactive' },
]

const newDpa = ref({
  name: '',
  description: '',
  dsaStatusId: null as number | null,
  startDate: '',
  endDate: '',
})

function openDpa(uuid: string) {
  router.push({ name: 'DataProcessingDetails', params: { uuid } })
}

async function openAddDialog() {
  if (props.subset) {
    allDpas.value = await dpaService.getAllDpas()
  } else {
    newDpa.value = { name: '', description: '', dsaStatusId: null, startDate: '', endDate: '' }
    nameTouched.value = false
    statusTouched.value = false
  }
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  newDpa.value = { name: '', description: '', dsaStatusId: null, startDate: '', endDate: '' }
  nameTouched.value = false
  statusTouched.value = false
  selectedSubset.value = []
}

async function saveDpa() {
  if (!newDpa.value.name || !newDpa.value.name.trim()) {
    nameTouched.value = true
  }
  if (newDpa.value.dsaStatusId == null) {
    statusTouched.value = true
  }
  if (!newDpa.value.name || !newDpa.value.name.trim() || newDpa.value.dsaStatusId == null) {
    toast.add({
      severity: 'error',
      summary: 'Validation error',
      detail: 'Please enter the required fields marked by *',
      life: 5000,
    })
    return
  }

  try {
    const payload: {
      name: string
      description?: string
      dsaStatusId: number
      startDate?: string
      endDate?: string
    } = {
      name: newDpa.value.name.trim(),
      dsaStatusId: newDpa.value.dsaStatusId!,
    }
    if (newDpa.value.description?.trim()) payload.description = newDpa.value.description.trim()
    if (newDpa.value.startDate) payload.startDate = newDpa.value.startDate
    if (newDpa.value.endDate) payload.endDate = newDpa.value.endDate

    const uuid = await dpaService.addDpa(payload)
    showAddDialog.value = false
    toast.add({
      severity: 'success',
      summary: 'DPA created',
      detail: `"${newDpa.value.name}" has been added.`,
      life: 3000,
    })
    emit('reload')
    router.push({ name: 'DataProcessingDetails', params: { uuid } })
  } catch (err) {
    console.error('Failed to add DPA', err)
    toast.add({
      severity: 'error',
      summary: 'Error',
      detail: 'Failed to create DPA. Please try again.',
      life: 5000,
    })
  }
}

function addDpasToSubset() {
  emit('addDpas', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeDpas() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeDpas', uuids)
  selectedData.value = []
}
/** After a main-list delete: clear the ticks and let the page reload the list. */
function onDeleted() {
  selectedData.value = []
  emit('reload')
}
</script>

<style scoped>
.dsm-table-header {
  display: flex;
  flex: 0 0 auto;
  margin-bottom: 0.5rem;
}
</style>
