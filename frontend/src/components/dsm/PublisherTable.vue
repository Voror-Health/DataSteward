<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Additionals/PublisherTable.vue.
  Supports add/remove for linking publishers.
-->
<template>
  <div style="display: flex; flex-direction: column">
    <div class="dsm-table-header">
      <Button v-if="canEdit" @click="openAddDialog" icon="fa-solid fa-plus" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="canEdit && selectedData.length > 0" @click="openConfirmation" icon="fa-solid fa-trash" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" :value="publishers" data-key="uuid"
      v-model:selection="selectedData">
      <Column selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 80%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openPublisher(data.uuid)">{{ data.name }}</Button>
        </template>
      </Column>
      <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
    </DataTable>
  </div>

  <!-- Add Publisher Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" header="Add publisher(s)" class="dsm-fixed-dialog">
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
            <Button class="clickableColumn" text @click="openPublisher(data.uuid)">{{ data.name }}</Button>
          </template>
        </Column>
        <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
      </DataTable>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="cancelAdd" />
      <Button label="Add publisher(s)" :disabled="selectedSubset.length === 0" @click="addPublishersToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} publisher{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removePublishers" />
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
import type { JsonOrganisation } from '@/services/organisation.service'
import * as orgService from '@/services/organisation.service'

withDefaults(
  defineProps<{
    publishers: JsonOrganisation[]
    /** Show the add/remove buttons (false for users who may not edit). */
    canEdit?: boolean
  }>(),
  { canEdit: true },
)

const emit = defineEmits<{
  addPublishers: [publishers: JsonOrganisation[]]
  removePublishers: [uuids: string[]]
}>()

const router = useRouter()
const selectedData = ref<JsonOrganisation[]>([])
const selectedSubset = ref<JsonOrganisation[]>([])
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const allOrganisations = ref<JsonOrganisation[]>([])

function openPublisher(uuid: string) {
  router.push({ name: 'OrganisationDetail', params: { uuid } })
}

async function openAddDialog() {
  allOrganisations.value = await orgService.searchOrganisations('')
  selectedSubset.value = []
  showAddDialog.value = true
}

function cancelAdd() {
  showAddDialog.value = false
  selectedSubset.value = []
}

function addPublishersToSubset() {
  emit('addPublishers', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removePublishers() {
  showConfirmation.value = false
  const uuids = selectedData.value.map(item => item.uuid)
  emit('removePublishers', uuids)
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
