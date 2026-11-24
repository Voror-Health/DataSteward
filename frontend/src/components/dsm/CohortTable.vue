<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Cohort/CohortTable.vue.
  `subset` mode includes add/remove dialogs for linking cohorts.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openNewDialog" icon="fa-solid fa-plus" aria-label="Add cohort" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="cohort" singular="cohort" plural="cohorts" @deleted="onDeleted" />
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
      :value="cohorts"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openCohort(data.uuid)">{{ data.name }}</Button>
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

  <!-- Add Cohort Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" header="Add cohort(s)" class="dsm-fixed-dialog">
    <div>
      <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
      <DataTable
        paginator
        :rows="5"
        :rows-per-page-options="[5, 10, 20, 50]"
        v-model:selection="selectedSubset"
        v-model:filters="subsetFilters"
        :global-filter-fields="['name']"
        :value="allCohorts"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 90%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openCohort(data.uuid)">{{ data.name }}</Button>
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
      <Button label="Add cohort(s)" :disabled="selectedSubset.length === 0" @click="addCohortsToSubset" />
    </template>
  </Dialog>

  <!-- New cohort (main list; original CohortEditor fields) -->
  <Dialog v-if="!subset" v-model:visible="showNewDialog" modal :closable="true" header="Add cohort" class="dsm-fixed-dialog">
    <div class="dsm-editor-grid" style="grid-template-columns: 1fr">
      <div class="dsm-field">
        <label for="cohortNewName">Name <span class="req">*</span></label>
        <InputText id="cohortNewName" v-model="newItem.name" maxlength="100" :invalid="newTouched && !newItem.name.trim()" />
      </div>
      <div class="dsm-field">
        <label for="cohortNewDescription">Description</label>
        <InputText id="cohortNewDescription" v-model="newItem.description" />
      </div>
      <div class="dsm-field">
        <label for="cohortNewTechnical">Technical definition</label>
        <Textarea id="cohortNewTechnical" v-model="newItem.technicalDefinition" rows="6" auto-resize />
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="showNewDialog = false" />
      <Button label="Save cohort" :loading="savingNew" @click="saveNew" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} cohort{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeCohorts" />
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
import type { JsonCohort } from '@/services/cohort.service'
import * as cohortService from '@/services/cohort.service'

const props = withDefaults(
  defineProps<{
    cohorts: JsonCohort[]
    subset?: boolean
    /** Show the add/remove buttons (false for users who may not edit). */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addCohorts: [cohorts: JsonCohort[]]
  removeCohorts: [uuids: string[]]
}>()

const router = useRouter()
const toast = useToast()
const expandedData = ref<JsonCohort[]>([])
const selectedData = ref<JsonCohort[]>([])
const selectedSubset = ref<JsonCohort[]>([])
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const allCohorts = ref<JsonCohort[]>([])

function openCohort(uuid: string) {
  router.push({ name: 'CohortDetails', params: { uuid } })
}

async function openAddDialog() {
  allCohorts.value = await cohortService.getAllCohorts()
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  selectedSubset.value = []
}

function addCohortsToSubset() {
  emit('addCohorts', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeCohorts() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeCohorts', uuids)
  selectedData.value = []
}
/** After a main-list delete: clear the ticks and let the page reload the list. */
function onDeleted() {
  selectedData.value = []
  emit('reload')
}
// ---- main list: add a new cohort (POST /cohort) and go to it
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
    const uuid = await saveItem('cohort', {
      name,
      description: newItem.value.description.trim() || undefined,
      technicalDefinition: newItem.value.technicalDefinition.trim() || undefined,
    })
    showNewDialog.value = false
    toast.add({ severity: 'success', summary: 'Added', detail: `"${name}" has been added.`, life: 3000 })
    emit('reload')
    router.push({ name: 'CohortDetails', params: { uuid } })
  } catch (err) {
    console.error('Failed to add cohort', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'cohorts'), life: 5000 })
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
