<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Region/RegionTable.vue. The add-region dialog
  has been restored; delete/edit remain deferred (P4 audit-compare writer).
  `subset` mode (used when this table is embedded in RegionDetail's Parent/Child
  regions tabs) includes add/remove dialogs for linking regions.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" :aria-label="'Add region'" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="region" singular="region" plural="regions" @deleted="onDeleted" />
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
      :value="regions"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openRegion(data.uuid)">{{ data.name }}</Button>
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

  <!-- Add Region Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" :header="subset ? 'Add region(s)' : 'Add region'" class="dsm-fixed-dialog">
    <div v-if="!subset" style="display:flex; flex-direction:column; gap: 12px; padding: 8px 0">
      <div style="display:flex; flex-direction:row; gap: 12px">
        <div class="dsm-field" style="flex: 1">
          <label for="regionName">Region Name <span style="color:red">*</span></label>
          <InputText id="regionName" v-model="newRegion.name" :invalid="!newRegion.name && nameTouched" style="width:100%" />
        </div>
        <div class="dsm-field" style="flex: 1">
          <label for="regionDescription">Description</label>
          <InputText id="regionDescription" v-model="newRegion.description" style="width:100%" />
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
        :value="allRegions"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 90%">
          <template #body="{ data }">
            <Button class="clickableColumn" text @click="openRegion(data.uuid)">{{ data.name }}</Button>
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
      <Button v-if="!subset" label="Save region" :disabled="!newRegion.name" @click="saveRegion" />
      <Button v-else label="Add region(s)" :disabled="selectedSubset.length === 0" @click="addRegionsToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} region{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeRegions" />
      </div>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import InputText from 'primevue/inputtext'
import Dialog from 'primevue/dialog'
import { FilterMatchMode } from '@primevue/core/api'
import ListDeleteButton from '@/components/dsm/ListDeleteButton.vue'
import { useToast } from 'primevue/usetoast'
import type { JsonRegion } from '@/services/region.service'
import * as regionService from '@/services/region.service'

const props = withDefaults(
  defineProps<{
    regions: JsonRegion[]
    subset?: boolean
    /** Show add / remove in subset mode. Off for non-admins where the parent page's writes are admin-only. */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addRegions: [regions: JsonRegion[]]
  removeRegions: [uuids: string[]]
}>()

const router = useRouter()
const toast = useToast()
const expandedData = ref<JsonRegion[]>([])
const selectedData = ref<JsonRegion[]>([])
const selectedSubset = ref<JsonRegion[]>([])
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const nameTouched = ref(false)
const newRegion = ref({ name: '', description: '' })
const allRegions = ref<JsonRegion[]>([])

function openRegion(uuid: string) {
  router.push({ name: 'RegionDetail', params: { uuid } })
}

async function openAddDialog() {
  if (props.subset) {
    allRegions.value = await regionService.getAllRegions()
  } else {
    newRegion.value = { name: '', description: '' }
    nameTouched.value = false
  }
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  newRegion.value = { name: '', description: '' }
  nameTouched.value = false
  selectedSubset.value = []
}

async function saveRegion() {
  if (!newRegion.value.name || !newRegion.value.name.trim()) {
    nameTouched.value = true
    toast.add({
      severity: 'error',
      summary: 'Validation error',
      detail: 'Region name is required.',
      life: 5000,
    })
    return
  }

  try {
    const uuid = await regionService.addRegion({
      name: newRegion.value.name.trim(),
      description: newRegion.value.description?.trim() || undefined,
    })
    showAddDialog.value = false
    toast.add({
      severity: 'success',
      summary: 'Region created',
      detail: `"${newRegion.value.name}" has been added.`,
      life: 3000,
    })
    emit('reload')
    router.push({ name: 'RegionDetail', params: { uuid } })
  } catch (err) {
    console.error('Failed to add region', err)
    toast.add({
      severity: 'error',
      summary: 'Error',
      detail: 'Failed to create region. Please try again.',
      life: 5000,
    })
  }
}

function addRegionsToSubset() {
  emit('addRegions', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeRegions() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removeRegions', uuids)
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
