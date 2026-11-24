<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Additionals/SubscriberTable.vue. Add/remove (same dialogs as
  PublisherTable) only when `canEdit` is set; it is off by default, so DsaDetail stays read-only.
  The parent saves the change (ProjectDetail: POST /project/updateMappings).
-->
<template>
  <div style="display: flex; flex-direction: column">
    <div v-if="canEdit" class="dsm-table-header">
      <Button @click="openAddDialog" icon="fa-solid fa-plus" text style="width: 32px; height:32px; margin-right: 10px; border-radius:50%; text-align:left" />
      <Button v-if="selectedData.length > 0" @click="openConfirmation" icon="fa-solid fa-trash" text style="width: 32px; height:32px; margin-left: 6px; border-radius:50%" />
    </div>
    <DataTable paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" :value="subscribers" data-key="uuid"
      v-model:selection="selectedData">
      <Column v-if="canEdit" selection-mode="multiple" />
      <Column field="name" sortable header="Name" style="width: 80%">
        <template #body="{ data }">
          <Button class="clickableColumn" text @click="openSubscriber(data.uuid)">{{ data.name }}</Button>
        </template>
      </Column>
      <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
    </DataTable>
  </div>

  <!-- Add Subscriber Dialog -->
  <Dialog v-model:visible="showAddDialog" modal :closable="true" header="Add subscriber(s)" class="dsm-fixed-dialog">
    <div>
      <InputText v-model="subsetFilters['global'].value" type="text" placeholder="Search" style="margin-bottom: 8px" />
      <DataTable
        paginator
        :rows="5"
        :rows-per-page-options="[5, 10, 20, 50]"
        v-model:selection="selectedSubset"
        v-model:filters="subsetFilters"
        :global-filter-fields="['name', 'odsCode']"
        :value="allOrganisations"
        data-key="uuid"
      >
        <Column selection-mode="multiple" />
        <Column field="name" sortable header="Name" style="width: 80%" />
        <Column field="odsCode" sortable header="ODS Code" style="width: 20%" />
      </DataTable>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="cancelAdd" />
      <Button label="Add subscriber(s)" :disabled="selectedSubset.length === 0" @click="addSubscribersToSubset" />
    </template>
  </Dialog>

  <!-- Confirm Removal Dialog -->
  <Dialog v-model:visible="showConfirmation" modal :closable="true" header="Confirm removal" class="dialog-confirmation">
    <div>Are you sure you want to remove {{ selectedData.length }} subscriber{{ selectedData.length > 1 ? 's' : '' }}?</div>
    <template #footer>
      <div style="float:right">
        <Button text label="Cancel" @click="showConfirmation = false" />
        <Button severity="danger" label="Remove" @click="removeSubscribers" />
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
    subscribers: JsonOrganisation[]
    /** Show the add/remove buttons. Off by default (read-only). */
    canEdit?: boolean
  }>(),
  { canEdit: false },
)

const emit = defineEmits<{
  addSubscribers: [subscribers: JsonOrganisation[]]
  removeSubscribers: [uuids: string[]]
}>()

const router = useRouter()
const selectedData = ref<JsonOrganisation[]>([])
const selectedSubset = ref<JsonOrganisation[]>([])
const subsetFilters = ref({ global: { value: null as string | null, matchMode: FilterMatchMode.CONTAINS } })
const showAddDialog = ref(false)
const showConfirmation = ref(false)
const allOrganisations = ref<JsonOrganisation[]>([])

function openSubscriber(uuid: string) {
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

function addSubscribersToSubset() {
  emit('addSubscribers', selectedSubset.value)
  showAddDialog.value = false
  selectedSubset.value = []
}

function openConfirmation() {
  showConfirmation.value = true
}

function removeSubscribers() {
  showConfirmation.value = false
  emit('removeSubscribers', selectedData.value.map(item => item.uuid))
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
