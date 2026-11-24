<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Organisation/OrganisationTable.vue.
  Main mode: add/delete organisations. Subset mode: add/remove linked organisations.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" aria-label="Add organisation" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filterValue" type="text" placeholder="Search" @keydown.enter="onFilter" />
      </div>
      <!-- As the original: delete is on the main list, for admins; tick rows first. -->
      <span v-if="canEdit" :title="selectedData.length === 0 ? 'Select organisations to delete' : 'Delete selected organisations'" style="margin-left: 6px">
        <Button @click="openConfirmation" :disabled="selectedData.length === 0" icon="fa-solid fa-trash" aria-label="Delete selected organisations" text style="width: 32px; height:32px; border-radius:50%" />
      </span>
    </div>
    <div v-if="subset && canEdit" class="dsm-table-header">
      <Button @click="openAddDialog" icon="fa-solid fa-plus" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="selectedData.length > 0" @click="openConfirmation" icon="fa-solid fa-trash" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable
      :value="organisations"
      :lazy="!subset"
      :total-records="!subset ? organisationTotal : undefined"
      @page="!subset ? onPage($event) : undefined"
      @sort="!subset ? onSort($event) : undefined"
      :rows="subset ? 5 : 20"
      :rows-per-page-options="[5, 10, 20, 50]"
      :scrollable="!subset"
      :scroll-height="subset ? undefined : 'flex'"
      :style="subset ? '' : 'flex: 1 1 auto; min-height: 0;'"
      paginator
      v-model:selection="selectedData"
      data-key="uuid"
      paginator-template="FirstPageLink PrevPageLink CurrentPageReport NextPageLink LastPageLink RowsPerPageDropdown"
      current-page-report-template="{first} to {last} of {totalRecords}"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 80%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openOrganisation(data.uuid)">{{ data.name }}</Button>
        </template>
      </Column>
      <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
    </DataTable>
  </div>

  <!-- Add Organisation Dialog (Main Mode - Create new) -->
  <Dialog v-if="!subset" v-model:visible="showAddDialog" modal :closable="true" header="Add organisation" class="dsm-fixed-dialog">
    <OrganisationEditor ref="editor" />
    <template #footer>
      <Button text label="Cancel" @click="cancelAdd" />
      <Button label="Save organisation" @click="saveOrganisation" />
    </template>
  </Dialog>

  <!-- Add Organisation Dialog (Subset Mode - Link existing) -->
  <Dialog v-if="subset" v-model:visible="showAddDialog" modal :closable="true" header="Add organisation(s)" class="dsm-fixed-dialog">
    <div>
      <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
      <DataTable
        paginator
        :rows="5"
        :rows-per-page-options="[5, 10, 20, 50]"
        v-model:selection="selectedSubset"
        v-model:filters="subsetFilters"
        :global-filter-fields="['name']"
        :value="allOrganisations"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 80%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openOrganisation(data.uuid)">{{ data.name }}</Button>
          </template>
        </Column>
        <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
      </DataTable>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="cancelAdd" />
      <Button label="Add organisation(s)" :disabled="selectedSubset.length === 0" @click="addOrganisationsToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Deletion/Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" :header="subset ? 'Confirm removal' : 'Confirm deletion'" class="dialog-confirmation">
    <div v-if="subset">Are you sure you want to remove {{ selectedData.length }} organisation{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <div v-else>Are you sure you want to permanently delete {{ selectedData.length }} organisation{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button v-if="subset" severity="danger" label="Remove" @click="removeOrganisations" />
        <Button v-else severity="danger" label="Delete" @click="deleteOrganisations" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import DataTable, { type DataTablePageEvent, type DataTableSortEvent } from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import InputText from 'primevue/inputtext'
import Dialog from 'primevue/dialog'
import { FilterMatchMode } from '@primevue/core/api'
import { useToast } from 'primevue/usetoast'
import type { JsonOrganisation } from '@/services/organisation.service'
import * as orgService from '@/services/organisation.service'
import OrganisationEditor from '@/components/dsm/OrganisationEditor.vue'

const props = withDefaults(
  defineProps<{
    organisations: JsonOrganisation[]
    organisationTotal?: number
    subset?: boolean
    /** Show add / delete (main list) or add / remove (subset). Off for non-admins where the API is admin-only. */
    canEdit?: boolean
  }>(),
  { subset: false, organisationTotal: 0, canEdit: true },
)

const emit = defineEmits<{
  loadLazyData: [params: LazyParams]
  filterValue: [params: LazyParams]
  addOrganisations: [organisations: JsonOrganisation[]]
  removeOrganisations: [uuids: string[]]
  reload: []
}>()

const router = useRouter()
const toast = useToast()
const editor = ref<InstanceType<typeof OrganisationEditor> | null>(null)
const filterValue = ref<string | null>(null)
const selectedData = ref<JsonOrganisation[]>([])
const selectedSubset = ref<JsonOrganisation[]>([])
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const allOrganisations = ref<JsonOrganisation[]>([])

interface LazyParams {
  page: number
  first: number
  rows: number
  sortField: string | null
  sortOrder: number | null
  filters: string | null
}

const lazyParams = ref<LazyParams>({ page: 0, first: 0, rows: 20, sortField: null, sortOrder: null, filters: null })

function onPage(event: DataTablePageEvent) {
  lazyParams.value = { ...lazyParams.value, ...event }
  emitMainLoad()
}
function onSort(event: DataTableSortEvent) {
  lazyParams.value = { ...lazyParams.value, ...event }
  emitMainLoad()
}
function onFilter() {
  lazyParams.value.filters = filterValue.value
  lazyParams.value.first = 0
  lazyParams.value.page = 0
  emit('filterValue', lazyParams.value)
}
function emitMainLoad() {
  if (filterValue.value) lazyParams.value.filters = filterValue.value
  emit('loadLazyData', lazyParams.value)
}

function openOrganisation(uuid: string) {
  router.push({ name: 'OrganisationDetail', params: { uuid } })
}

async function openAddDialog() {
  if (props.subset) {
    const results = await orgService.searchOrganisations('')
    allOrganisations.value = results
  }
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  selectedSubset.value = []
}

async function saveOrganisation() {
  if (editor.value) {
    const success = await editor.value.saveOrganisation()
    if (success) {
      showAddDialog.value = false
      emit('reload')
    }
  }
}

function addOrganisationsToSubset() {
  emit('addOrganisations', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeOrganisations() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeOrganisations', uuids)
  selectedData.value = []
}

async function deleteOrganisations() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  try {
    await orgService.deleteOrganisations(uuids)
    toast.add({
      severity: 'success',
      summary: 'Deleted',
      detail: `${uuids.length} organisation(s) deleted.`,
      life: 3000,
    })
    emit('reload')
  } catch (err: any) {
    console.error('Failed to delete organisations', err)
    toast.add({
      severity: 'error',
      summary: 'Not deleted',
      detail: err?.response?.status === 403 ? 'Only DataSteward admins can delete organisations.' : 'Failed to delete organisations.',
      life: 5000,
    })
  }
  selectedData.value = []
}
</script>

<style scoped>
.dsm-table-header {
  display: flex;
  flex: 0 0 auto;
  margin-bottom: 0.5rem;
}
</style>
