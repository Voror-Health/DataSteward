<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Project/ProjectTable.vue. Projects are created from Projects.vue ("Add project") and
  edited on ProjectDetail (ProjectEditor). With canEdit: the main list can delete projects, and `subset` mode (cohort and
  data set pages) can add/remove linked projects. Expansion row shows `summary` (Project's field name), not
  `description` like the other entity tables.
-->
<template>
  <div :class="subset ? '' : 'dsm-flex-table-container'" :style="subset ? 'display:flex; flex-direction:column' : ''">
    <div v-if="!subset" class="dsm-table-header">
      <div style="display:flex; flex-direction:row">
        <InputText v-model="filters['global'].value" type="text" placeholder="Search" />
        <ListDeleteButton v-if="canEdit" :selected="selectedData" kind="project" singular="project" plural="projects" @deleted="onDeleted" />
      </div>
    </div>
    <div v-if="subset && canEdit" class="dsm-table-header">
      <Button @click="openAddDialog" icon="fa-solid fa-plus" aria-label="Link projects" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="selectedData.length > 0" @click="showConfirmation = true" icon="fa-solid fa-trash" aria-label="Unlink selected projects" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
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
      :value="projects"
      data-key="uuid"
    >
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openProject(data.uuid)">{{ data.name }}</Button>
        </template>
      </Column>
      <Column expander />
      <template #expansion="{ data }">
        <div style="display: flex">
          <div style="display: inline; padding-right: 10%">
            <p>Summary: <b>{{ data.summary }}</b></p>
          </div>
        </div>
      </template>
    </DataTable>
  </div>

  <!-- Link projects (subset) -->
  <Dialog v-if="subset" v-model:visible="showAddDialog" modal :closable="true" header="Add project(s)" class="dsm-fixed-dialog">
    <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
    <DataTable
      paginator
      :rows="5"
      :rows-per-page-options="[5, 10, 20, 50]"
      v-model:selection="selectedSubset"
      v-model:filters="subsetFilters"
      :global-filter-fields="['name']"
      :value="allProjects"
      data-key="uuid"
    >
      <Column selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 90%" />
    </DataTable>
    <template #footer>
      <Button text label="Cancel" @click="showAddDialog = false" />
      <Button label="Add project(s)" :disabled="selectedSubset.length === 0" @click="addProjectsToSubset" />
    </template>
  </Dialog>

  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} project{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeProjects" />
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
import { FilterMatchMode } from '@primevue/core/api'
import ListDeleteButton from '@/components/dsm/ListDeleteButton.vue'
import type { JsonProject } from '@/services/project.service'
import * as projectService from '@/services/project.service'

withDefaults(
  defineProps<{
    projects: JsonProject[]
    subset?: boolean
    /** Main list: delete. Subset: add / remove links. Off for users who may not edit. */
    canEdit?: boolean
  }>(),
  { subset: false, canEdit: false },
)

const emit = defineEmits<{
  reload: []
  addProjects: [projects: JsonProject[]]
  removeProjects: [uuids: string[]]
}>()

const router = useRouter()
const expandedData = ref<JsonProject[]>([])
const selectedData = ref<JsonProject[]>([])
const selectedSubset = ref<JsonProject[]>([])
const allProjects = ref<JsonProject[]>([])
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const filters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })

function openProject(uuid: string) {
  router.push({ name: 'ProjectDetails', params: { uuid } })
}

async function openAddDialog() {
  allProjects.value = await projectService.getAllProjects()
  selectedSubset.value = []
  showAddDialog.value = true
}

function addProjectsToSubset() {
  emit('addProjects', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function removeProjects() {
  showConfirmation.value = false
  emit('removeProjects', selectedData.value.map((p) => p.uuid))
  selectedData.value = []
}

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
