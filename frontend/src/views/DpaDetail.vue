<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/DPA/DataProcessingDetails.vue.
  All relationship tabs have add/remove dialogs wired up. As the original, the pencil puts DpaEditor into edit mode
  (POST /dpa with the uuid); the pencil and the add/remove buttons are shown only to DataSteward admins
  (isDataStewardAdmin), and the API enforces the same rule (403).
-->
<template>
  <Card v-if="!loading && dpa" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-file-import" :title="title" :subtitle="dpa.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit processing agreement" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save processing agreement" :loading="saving" @click="saveDpa" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <div class="subtitle">
          <Tag :severity="isActive ? 'success' : 'danger'" :value="statusName" />
          <span v-if="dpa.startDate || dpa.endDate">{{ formatDate(dpa.startDate) }} &ndash; {{ formatDate(dpa.endDate) }}</span>
        </div>
        <DpaEditor ref="editor" :dpa="dpa" :editable="editMode" @dpa-updated="onSaved" />
        <div style="margin-top: 2vh">
          <TabView style="width: 100%" scrollable>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Purposes</span>
                  <Badge :value="purposes.length || ''" :class="purposes.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <BasicTable :data="purposes" data-type="purpose" :can-edit="canEdit" @changed="(l, s) => savePurposes('purposes', l, s)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Benefits</span>
                  <Badge :value="benefits.length || ''" :class="benefits.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <BasicTable :data="benefits" data-type="benefit" :can-edit="canEdit" @changed="(l, s) => savePurposes('benefits', l, s)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Regions</span>
                  <Badge :value="regions.length || ''" :class="regions.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <RegionTable :regions="regions" subset :can-edit="canEdit" @add-regions="addRegions" @remove-regions="removeRegions" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Publishers</span>
                  <Badge :value="publishers.length || ''" :class="publishers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <PublisherTable :can-edit="canEdit" :publishers="publishers" @add-publishers="addPublishers" @remove-publishers="removePublishers" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Documents</span>
                  <Badge :value="documents.length || ''" :class="documents.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DocumentTable :data="documents" :can-edit="canEdit" @add-document="addDoc" @remove-documents="removeDocs" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Cohorts</span>
                  <Badge :value="cohorts.length || ''" :class="cohorts.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <CohortTable :cohorts="cohorts" subset :can-edit="canEdit" @add-cohorts="addCohorts" @remove-cohorts="removeCohorts" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Data sets</span>
                  <Badge :value="dataSets.length || ''" :class="dataSets.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DataSetTable :data-sets="dataSets" subset :can-edit="canEdit" @add-data-sets="addDataSets" @remove-data-sets="removeDataSets" />
            </TabPanel>
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Data processing agreement not found.</p>
</template>

<script setup lang="ts">
import { ref, onMounted, watch, computed } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Card from 'primevue/card'
import TabView from 'primevue/tabview'
import TabPanel from 'primevue/tabpanel'
import Badge from 'primevue/badge'
import Button from 'primevue/button'
import Tag from 'primevue/tag'
import PageHeader from '@/components/PageHeader.vue'
import RegionTable from '@/components/dsm/RegionTable.vue'
import CohortTable from '@/components/dsm/CohortTable.vue'
import DataSetTable from '@/components/dsm/DataSetTable.vue'
import BasicTable from '@/components/dsm/BasicTable.vue'
import PublisherTable from '@/components/dsm/PublisherTable.vue'
import DocumentTable from '@/components/dsm/DocumentTable.vue'
import DpaEditor from '@/components/dsm/DpaEditor.vue'
import { isDataStewardAdmin, writeErrorDetail } from '@/services/admin'
import { agreementStatusOptions } from '@/services/dsa.service'
import * as dpaService from '@/services/dpa.service'
import { useAttachments } from '@/services/useAttachments'
import type { JsonDPA } from '@/services/dpa.service'
import type { JsonPurpose, JsonDocumentation } from '@/services/dsa.service'
import type { JsonRegion } from '@/services/region.service'
import type { JsonCohort } from '@/services/cohort.service'
import type { JsonDataSet } from '@/services/dataset.service'
import type { JsonOrganisation } from '@/services/organisation.service'

const route = useRoute()
const toast = useToast()
const title = 'Data processing agreement details'

const dpa = ref<JsonDPA | null>(null)
const purposes = ref<JsonPurpose[]>([])
const benefits = ref<JsonPurpose[]>([])
const regions = ref<JsonRegion[]>([])
const publishers = ref<JsonOrganisation[]>([])
const documents = ref<JsonDocumentation[]>([])
const cohorts = ref<JsonCohort[]>([])
const dataSets = ref<JsonDataSet[]>([])
const loading = ref(true)

// Purposes / benefits / documents tabs (admins): each change is saved at once.
const { savePurposes, addDoc, removeDocs } = useAttachments('dpa', 'processing agreements', () => dpa.value?.uuid, {
  purposes: { list: purposes, reload: dpaService.getDpaPurposes },
  benefits: { list: benefits, reload: dpaService.getDpaBenefits },
  documents: { list: documents, reload: dpaService.getDpaDocuments },
})

const canEdit = isDataStewardAdmin()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof DpaEditor> | null>(null)

const isActive = computed(() => dpa.value?.dsaStatusId === 0)
const statusName = computed(
  () => agreementStatusOptions.find((o) => o.num === dpa.value?.dsaStatusId)?.name ?? 'Unknown status',
)

function formatDate(d?: string) {
  if (!d) return '…'
  const [y, m, day] = d.split('-')
  return `${day}/${m}/${y}`
}

async function saveDpa() {
  if (!editor.value) return
  saving.value = true
  try {
    if (await editor.value.saveDpa()) editMode.value = false
  } finally {
    saving.value = false
  }
}

function cancelEdit() {
  editor.value?.cancelEdits()
  editMode.value = false
}

async function onSaved() {
  if (!dpa.value) return
  dpa.value = await dpaService.getDpa(dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Processing agreement saved', life: 3000 })
}

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const [d, purp, ben, regs, pubs, docs, coh, ds] = await Promise.all([
      dpaService.getDpa(uuid),
      dpaService.getDpaPurposes(uuid),
      dpaService.getDpaBenefits(uuid),
      dpaService.getDpaRegions(uuid),
      dpaService.getDpaPublishers(uuid),
      dpaService.getDpaDocuments(uuid),
      dpaService.getDpaCohorts(uuid),
      dpaService.getDpaDataSets(uuid),
    ])
    dpa.value = d
    purposes.value = purp
    benefits.value = ben
    regions.value = regs
    publishers.value = pubs
    documents.value = docs
    cohorts.value = coh
    dataSets.value = ds
  } finally {
    loading.value = false
  }
}

// Helper to build a UUID->name map from an array
function toMap(items: { uuid: string; name: string }[]): Record<string, string> {
  const map: Record<string, string> = {}
  for (const item of items) {
    map[item.uuid] = item.name
  }
  return map
}

// Helper to reload a specific relationship
async function reloadRelationship(type: string, uuid: string) {
  switch (type) {
    case 'regions':
      regions.value = await dpaService.getDpaRegions(uuid)
      break
    case 'publishers':
      publishers.value = await dpaService.getDpaPublishers(uuid)
      break
    case 'cohorts':
      cohorts.value = await dpaService.getDpaCohorts(uuid)
      break
    case 'dataSets':
      dataSets.value = await dpaService.getDpaDataSets(uuid)
      break
  }
}

// Helper to update mappings via API
async function updateMappings(updates: {
  regions?: Record<string, string>
  publishers?: Record<string, string>
  cohorts?: Record<string, string>
  dataSets?: Record<string, string>
}) {
  if (!dpa.value) return
  const payload: any = {
    uuid: dpa.value.uuid,
    name: dpa.value.name,
    ...updates,
  }
  try {
    await dpaService.updateDpaMappings(payload)
  } catch (err) {
    console.error('Failed to update DPA mappings', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'processing agreements'), life: 5000 })
    throw err
  }
}

// Regions handlers
async function addRegions(regionsList: JsonRegion[]) {
  if (!dpa.value) return
  const currentMap = toMap(regions.value)
  for (const r of regionsList) {
    currentMap[r.uuid] = r.name
  }
  await updateMappings({ regions: currentMap })
  await reloadRelationship('regions', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${regionsList.length} region(s) linked.`, life: 3000 })
}

async function removeRegions(uuids: string[]) {
  if (!dpa.value) return
  const currentMap = toMap(regions.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ regions: currentMap })
  await reloadRelationship('regions', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} region(s) unlinked.`, life: 3000 })
}

// Publishers handlers
async function addPublishers(orgs: JsonOrganisation[]) {
  if (!dpa.value) return
  const currentMap = toMap(publishers.value)
  for (const o of orgs) {
    currentMap[o.uuid] = o.name
  }
  await updateMappings({ publishers: currentMap })
  await reloadRelationship('publishers', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${orgs.length} publisher(s) linked.`, life: 3000 })
}

async function removePublishers(uuids: string[]) {
  if (!dpa.value) return
  const currentMap = toMap(publishers.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ publishers: currentMap })
  await reloadRelationship('publishers', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} publisher(s) unlinked.`, life: 3000 })
}

// Cohorts handlers
async function addCohorts(cohortsList: JsonCohort[]) {
  if (!dpa.value) return
  const currentMap = toMap(cohorts.value)
  for (const c of cohortsList) {
    currentMap[c.uuid] = c.name
  }
  await updateMappings({ cohorts: currentMap })
  await reloadRelationship('cohorts', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${cohortsList.length} cohort(s) linked.`, life: 3000 })
}

async function removeCohorts(uuids: string[]) {
  if (!dpa.value) return
  const currentMap = toMap(cohorts.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ cohorts: currentMap })
  await reloadRelationship('cohorts', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} cohort(s) unlinked.`, life: 3000 })
}

// DataSets handlers
async function addDataSets(dsList: JsonDataSet[]) {
  if (!dpa.value) return
  const currentMap = toMap(dataSets.value)
  for (const ds of dsList) {
    currentMap[ds.uuid] = ds.name
  }
  await updateMappings({ dataSets: currentMap })
  await reloadRelationship('dataSets', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dsList.length} data set(s) linked.`, life: 3000 })
}

async function removeDataSets(uuids: string[]) {
  if (!dpa.value) return
  const currentMap = toMap(dataSets.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ dataSets: currentMap })
  await reloadRelationship('dataSets', dpa.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} data set(s) unlinked.`, life: 3000 })
}

onMounted(() => load(route.params.uuid as string))
watch(
  () => route.params.uuid,
  (uuid) => uuid && load(uuid as string),
)
</script>

<style scoped>
.subtitle {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  color: #555;
  font-size: 0.9rem;
  margin: 0.25rem 0 0.5rem 2rem;
}
.tab-header-wrapper {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  white-space: nowrap;
}
</style>
