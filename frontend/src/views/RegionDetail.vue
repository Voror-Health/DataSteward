<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Region/RegionDetails.vue. All relationship
  tabs reuse the real subset table components with add/remove dialogs wired up. As the original, the pencil puts the
  details form (ItemEditor: name, description) into edit mode (POST /region with the uuid). The pencil and the
  add/remove buttons are shown only to DataSteward admins; the API enforces the same rule (403).
-->
<template>
  <Card v-if="!loading && region" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-globe-europe" :title="title" :subtitle="region.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit region" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save region" :loading="saving" @click="saveRegion" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <ItemEditor ref="editor" :item="region" kind="region" label="region" :technical="false" :editable="editMode" @item-updated="onSaved" />
        <div style="margin-top: 2vh">
          <TabView style="width: 100%" scrollable>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Sharing agreements</span>
                  <Badge :value="sharingAgreements.length || ''" :class="sharingAgreements.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DsaTable :dsas="sharingAgreements" subset :can-edit="canEdit" @add-dsas="addDsas" @remove-dsas="removeDsas" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Processing agreements</span>
                  <Badge :value="processingAgreements.length || ''" :class="processingAgreements.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DpaTable :dpas="processingAgreements" subset :can-edit="canEdit" @add-dpas="addDpas" @remove-dpas="removeDpas" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Parent regions</span>
                  <Badge :value="parentRegions.length || ''" :class="parentRegions.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <RegionTable :regions="parentRegions" subset :can-edit="canEdit" @add-regions="addParentRegions" @remove-regions="removeParentRegions" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Child regions</span>
                  <Badge :value="childRegions.length || ''" :class="childRegions.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <RegionTable :regions="childRegions" subset :can-edit="canEdit" @add-regions="addChildRegions" @remove-regions="removeChildRegions" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Organisations</span>
                  <Badge :value="organisations.length || ''" :class="organisations.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <OrganisationTable :organisations="organisations" subset :can-edit="canEdit" @add-organisations="addOrganisations" @remove-organisations="removeOrganisations" />
            </TabPanel>
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Region not found.</p>
</template>

<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Card from 'primevue/card'
import TabView from 'primevue/tabview'
import TabPanel from 'primevue/tabpanel'
import Badge from 'primevue/badge'
import Button from 'primevue/button'
import PageHeader from '@/components/PageHeader.vue'
import RegionTable from '@/components/dsm/RegionTable.vue'
import OrganisationTable from '@/components/dsm/OrganisationTable.vue'
import DsaTable from '@/components/dsm/DsaTable.vue'
import DpaTable from '@/components/dsm/DpaTable.vue'
import ItemEditor from '@/components/dsm/ItemEditor.vue'
import { isDataStewardAdmin, writeErrorDetail } from '@/services/admin'
import * as regionService from '@/services/region.service'
import type { JsonRegion } from '@/services/region.service'
import type { JsonOrganisation } from '@/services/organisation.service'
import type { JsonDSA } from '@/services/dsa.service'
import type { JsonDPA } from '@/services/dpa.service'

const route = useRoute()
const toast = useToast()
const title = 'Region details'

const region = ref<JsonRegion | null>(null)
const parentRegions = ref<JsonRegion[]>([])
const childRegions = ref<JsonRegion[]>([])
const organisations = ref<JsonOrganisation[]>([])
const sharingAgreements = ref<JsonDSA[]>([])
const processingAgreements = ref<JsonDPA[]>([])
const loading = ref(true)

const canEdit = isDataStewardAdmin()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof ItemEditor> | null>(null)

async function saveRegion() {
  if (!editor.value) return
  saving.value = true
  try {
    if (await editor.value.save()) editMode.value = false
  } finally {
    saving.value = false
  }
}

function cancelEdit() {
  editor.value?.cancelEdits()
  editMode.value = false
}

async function onSaved() {
  if (!region.value) return
  region.value = await regionService.getRegion(region.value.uuid)
  toast.add({ severity: 'success', summary: 'Region saved', life: 3000 })
}

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const [r, parents, children, orgs, dsas, dpas] = await Promise.all([
      regionService.getRegion(uuid),
      regionService.getParentRegions(uuid),
      regionService.getChildRegions(uuid),
      regionService.getOrganisationsForRegion(uuid),
      regionService.getSharingAgreementsForRegion(uuid),
      regionService.getProcessingAgreementsForRegion(uuid),
    ])
    region.value = r
    parentRegions.value = parents
    childRegions.value = children
    organisations.value = orgs
    sharingAgreements.value = dsas
    processingAgreements.value = dpas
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
async function reloadRelationship(type: 'parents' | 'children' | 'orgs' | 'dsas' | 'dpas', uuid: string) {
  switch (type) {
    case 'parents':
      parentRegions.value = await regionService.getParentRegions(uuid)
      break
    case 'children':
      childRegions.value = await regionService.getChildRegions(uuid)
      break
    case 'orgs':
      organisations.value = await regionService.getOrganisationsForRegion(uuid)
      break
    case 'dsas':
      sharingAgreements.value = await regionService.getSharingAgreementsForRegion(uuid)
      break
    case 'dpas':
      processingAgreements.value = await regionService.getProcessingAgreementsForRegion(uuid)
      break
  }
}

// Helper to update mappings via API
async function updateMappings(updates: {
  sharingAgreements?: Record<string, string>
  processingAgreements?: Record<string, string>
  parentRegions?: Record<string, string>
  childRegions?: Record<string, string>
  organisations?: Record<string, string>
}) {
  if (!region.value) return
  const payload: JsonRegion = {
    uuid: region.value.uuid,
    name: region.value.name,
    ...updates,
  }
  try {
    await regionService.updateRegionMappings(payload)
  } catch (err) {
    // Stops the calling add/remove handler (no success toast, no reload).
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'regions'), life: 5000 })
    throw err
  }
}

// Sharing agreements handlers
async function addDsas(dsas: JsonDSA[]) {
  if (!region.value) return
  const currentMap = toMap(sharingAgreements.value)
  for (const dsa of dsas) {
    currentMap[dsa.uuid] = dsa.name
  }
  await updateMappings({ sharingAgreements: currentMap })
  await reloadRelationship('dsas', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dsas.length} sharing agreement(s) linked.`, life: 3000 })
}

async function removeDsas(uuids: string[]) {
  if (!region.value) return
  const currentMap = toMap(sharingAgreements.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ sharingAgreements: currentMap })
  await reloadRelationship('dsas', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} sharing agreement(s) unlinked.`, life: 3000 })
}

// Processing agreements handlers
async function addDpas(dpas: JsonDPA[]) {
  if (!region.value) return
  const currentMap = toMap(processingAgreements.value)
  for (const dpa of dpas) {
    currentMap[dpa.uuid] = dpa.name
  }
  await updateMappings({ processingAgreements: currentMap })
  await reloadRelationship('dpas', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dpas.length} processing agreement(s) linked.`, life: 3000 })
}

async function removeDpas(uuids: string[]) {
  if (!region.value) return
  const currentMap = toMap(processingAgreements.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ processingAgreements: currentMap })
  await reloadRelationship('dpas', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} processing agreement(s) unlinked.`, life: 3000 })
}

// Parent regions handlers
async function addParentRegions(regions: JsonRegion[]) {
  if (!region.value) return
  const currentMap = toMap(parentRegions.value)
  for (const r of regions) {
    currentMap[r.uuid] = r.name
  }
  await updateMappings({ parentRegions: currentMap })
  await reloadRelationship('parents', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${regions.length} parent region(s) linked.`, life: 3000 })
}

async function removeParentRegions(uuids: string[]) {
  if (!region.value) return
  const currentMap = toMap(parentRegions.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ parentRegions: currentMap })
  await reloadRelationship('parents', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} parent region(s) unlinked.`, life: 3000 })
}

// Child regions handlers
async function addChildRegions(regions: JsonRegion[]) {
  if (!region.value) return
  const currentMap = toMap(childRegions.value)
  for (const r of regions) {
    currentMap[r.uuid] = r.name
  }
  await updateMappings({ childRegions: currentMap })
  await reloadRelationship('children', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${regions.length} child region(s) linked.`, life: 3000 })
}

async function removeChildRegions(uuids: string[]) {
  if (!region.value) return
  const currentMap = toMap(childRegions.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ childRegions: currentMap })
  await reloadRelationship('children', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} child region(s) unlinked.`, life: 3000 })
}

// Organisations handlers
async function addOrganisations(orgs: JsonOrganisation[]) {
  if (!region.value) return
  const currentMap = toMap(organisations.value)
  for (const org of orgs) {
    currentMap[org.uuid] = org.name
  }
  await updateMappings({ organisations: currentMap })
  await reloadRelationship('orgs', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${orgs.length} organisation(s) linked.`, life: 3000 })
}

async function removeOrganisations(uuids: string[]) {
  if (!region.value) return
  const currentMap = toMap(organisations.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ organisations: currentMap })
  await reloadRelationship('orgs', region.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} organisation(s) unlinked.`, life: 3000 })
}

onMounted(() => load(route.params.uuid as string))
watch(
  () => route.params.uuid,
  (uuid) => uuid && load(uuid as string),
)
</script>

<style scoped>
.tab-header-wrapper {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  white-space: nowrap;
}
</style>
