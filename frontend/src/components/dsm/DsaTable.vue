<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/DSA/DataSharingAgreementTable.vue.
  `subset` mode includes add/remove dialogs for linking DSAs.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" :aria-label="'Add sharing agreement'" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="dsa" singular="sharing agreement" plural="sharing agreements" @deleted="onDeleted" />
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
      :value="dsas"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openDsa(data.uuid)">{{ data.name }}</Button>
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

  <!-- Add DSA Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" :header="subset ? 'Add sharing agreement(s)' : 'Add sharing agreement'" class="dsm-fixed-dialog">
    <div v-if="!subset" style="display:flex; flex-direction:column; gap: 12px; padding: 8px 0">
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="dsaName">Name <span style="color:red">*</span></label>
          <InputText id="dsaName" v-model="newDsa.name" :invalid="!newDsa.name && nameTouched" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="dsaDescription">Description</label>
          <InputText id="dsaDescription" v-model="newDsa.description" style="width:100%" />
        </div>
      </div>
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="dsaStatus">Status <span style="color:red">*</span></label>
          <Dropdown id="dsaStatus" v-model="newDsa.dsaStatusId" :options="statusOptions" option-value="num" option-label="name" :invalid="newDsa.dsaStatusId == null && statusTouched" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="dsaConsent">Consent model</label>
          <Dropdown id="dsaConsent" v-model="newDsa.consentModelId" :options="consentOptions" option-value="num" option-label="name" style="width:100%" />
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
        :value="allDsas"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 90%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openDsa(data.uuid)">{{ data.name }}</Button>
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
      <Button v-if="!subset" label="Save DSA" :disabled="!newDsa.name || newDsa.dsaStatusId == null" @click="saveDsa" />
      <Button v-else label="Add agreement(s)" :disabled="selectedSubset.length === 0" @click="addDsasToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} sharing agreement{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeDsas" />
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
import type { JsonDSA } from '@/services/dsa.service'
import * as dsaService from '@/services/dsa.service'

const props = withDefaults(
  defineProps<{
    dsas: JsonDSA[]
    subset?: boolean
    /** Show the add/remove buttons (false for users who may not edit). */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addDsas: [dsas: JsonDSA[]]
  removeDsas: [uuids: string[]]
}>()

const router = useRouter()
const toast = useToast()
const expandedData = ref<JsonDSA[]>([])
const selectedData = ref<JsonDSA[]>([])
const selectedSubset = ref<JsonDSA[]>([])
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const nameTouched = ref(false)
const statusTouched = ref(false)
const newDsa = ref({
  name: '',
  description: '',
  dsaStatusId: null as number | null,
  consentModelId: null as number | null,
})
const allDsas = ref<JsonDSA[]>([])

const statusOptions = [
  { num: 0, name: 'Active' },
  { num: 1, name: 'Inactive' },
]

const consentOptions = [
  { num: 0, name: 'Explicit Consent' },
  { num: 1, name: 'Implied Consent' },
]

function openDsa(uuid: string) {
  router.push({ name: 'DataSharingDetails', params: { uuid } })
}

async function openAddDialog() {
  if (props.subset) {
    allDsas.value = await dsaService.getAllDsas()
  } else {
    newDsa.value = { name: '', description: '', dsaStatusId: null, consentModelId: null }
    nameTouched.value = false
    statusTouched.value = false
  }
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  newDsa.value = { name: '', description: '', dsaStatusId: null, consentModelId: null }
  nameTouched.value = false
  statusTouched.value = false
  selectedSubset.value = []
}

async function saveDsa() {
  if (!newDsa.value.name || !newDsa.value.name.trim()) {
    nameTouched.value = true
  }
  if (newDsa.value.dsaStatusId == null) {
    statusTouched.value = true
  }
  if (!newDsa.value.name || !newDsa.value.name.trim() || newDsa.value.dsaStatusId == null) {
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
      consentModelId?: number
    } = {
      name: newDsa.value.name.trim(),
      dsaStatusId: newDsa.value.dsaStatusId!,
    }
    if (newDsa.value.description?.trim()) payload.description = newDsa.value.description.trim()
    if (newDsa.value.consentModelId != null) payload.consentModelId = newDsa.value.consentModelId

    const uuid = await dsaService.addDsa(payload)
    showAddDialog.value = false
    toast.add({
      severity: 'success',
      summary: 'DSA created',
      detail: `"${newDsa.value.name}" has been added.`,
      life: 3000,
    })
    emit('reload')
    router.push({ name: 'DataSharingDetails', params: { uuid } })
  } catch (err) {
    console.error('Failed to add DSA', err)
    toast.add({
      severity: 'error',
      summary: 'Error',
      detail: 'Failed to create DSA. Please try again.',
      life: 5000,
    })
  }
}

function addDsasToSubset() {
  emit('addDsas', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeDsas() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeDsas', uuids)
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
