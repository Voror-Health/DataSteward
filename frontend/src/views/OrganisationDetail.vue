<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Organisation/OrganisationDetails.vue.
  All relationship tabs have add/remove dialogs wired up. As the original, the pencil puts OrganisationEditor into
  edit mode (POST /organisation with the uuid); the pencil and the add/remove buttons are shown only to DataSteward
  admins (isDataStewardAdmin), and the API enforces the same rule (403).
-->
<template>
  <Card v-if="!loading && org" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-hospital" :title="title" :subtitle="org.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit organisation" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save organisation" :loading="saving" @click="saveOrganisation" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <div class="subtitle">
          <Tag :severity="org.active ? 'success' : 'danger'" :value="org.active ? 'Active' : 'Inactive'" />
          <span v-if="org.odsCode">ODS: {{ org.odsCode }}</span>
          <span>{{ typeName }}</span>
        </div>
        <OrganisationEditor ref="editor" :organisation="org" :editable="editMode" @organisation-updated="onSaved" />
        <div style="margin-top: 2vh">
          <TabView style="width: 100%" scrollable>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Addresses</span>
                  <Badge :value="addresses.length || ''" :class="addresses.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <AddressTable :data="addresses" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Regions</span>
                  <Badge :value="regions.length || ''" :class="regions.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <RegionTable :regions="regions" subset :can-edit="canEdit" @add-regions="addRegions" @remove-regions="removeRegions" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">DPA publishing to</span>
                  <Badge :value="dpaPublishing.length || ''" :class="dpaPublishing.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DpaTable :dpas="dpaPublishing" subset :can-edit="canEdit" @add-dpas="addDpaPublishing" @remove-dpas="removeDpaPublishing" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">DSA publishing to</span>
                  <Badge :value="dsaPublishing.length || ''" :class="dsaPublishing.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DsaTable :dsas="dsaPublishing" subset :can-edit="canEdit" @add-dsas="addDsaPublishing" @remove-dsas="removeDsaPublishing" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">DSA subscribing to</span>
                  <Badge :value="dsaSubscribing.length || ''" :class="dsaSubscribing.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DsaTable :dsas="dsaSubscribing" subset :can-edit="canEdit" @add-dsas="addDsaSubscribing" @remove-dsas="removeDsaSubscribing" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Child organisations</span>
                  <Badge :value="childOrganisations.length || ''" :class="childOrganisations.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <OrganisationTable :organisations="childOrganisations" subset :can-edit="canEdit" @add-organisations="addChildOrganisations" @remove-organisations="removeChildOrganisations" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Parent organisations</span>
                  <Badge :value="parentOrganisations.length || ''" :class="parentOrganisations.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <OrganisationTable :organisations="parentOrganisations" subset :can-edit="canEdit" @add-organisations="addParentOrganisations" @remove-organisations="removeParentOrganisations" />
            </TabPanel>
            <TabPanel v-if="!isService">
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Services</span>
                  <Badge :value="services.length || ''" :class="services.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <OrganisationTable :organisations="services" subset :can-edit="canEdit" @add-organisations="addServices" @remove-organisations="removeServices" />
            </TabPanel>
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Organisation not found.</p>
</template>

<script setup lang="ts">
import { ref, onMounted, watch, computed } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Card from 'primevue/card'
import TabView from 'primevue/tabview'
import TabPanel from 'primevue/tabpanel'
import Badge from 'primevue/badge'
import Tag from 'primevue/tag'
import PageHeader from '@/components/PageHeader.vue'
import RegionTable from '@/components/dsm/RegionTable.vue'
import OrganisationTable from '@/components/dsm/OrganisationTable.vue'
import DsaTable from '@/components/dsm/DsaTable.vue'
import DpaTable from '@/components/dsm/DpaTable.vue'
import AddressTable from '@/components/dsm/AddressTable.vue'
import OrganisationEditor from '@/components/dsm/OrganisationEditor.vue'
import Button from 'primevue/button'
import { isDataStewardAdmin, writeErrorDetail } from '@/services/admin'
import * as organisationService from '@/services/organisation.service'
import type { JsonOrganisation, JsonAddress, OrganisationType } from '@/services/organisation.service'
import type { JsonRegion } from '@/services/region.service'
import type { JsonDSA } from '@/services/dsa.service'
import type { JsonDPA } from '@/services/dpa.service'

const route = useRoute()
const toast = useToast()
const title = 'Organisation details'

const org = ref<JsonOrganisation | null>(null)
const addresses = ref<JsonAddress[]>([])
const regions = ref<JsonRegion[]>([])
const parentOrganisations = ref<JsonOrganisation[]>([])
const childOrganisations = ref<JsonOrganisation[]>([])
const services = ref<JsonOrganisation[]>([])
const dpaPublishing = ref<JsonDPA[]>([])
const dsaPublishing = ref<JsonDSA[]>([])
const dsaSubscribing = ref<JsonDSA[]>([])
const organisationTypes = ref<OrganisationType[]>([])
const loading = ref(true)

const isService = computed(() => org.value?.isService === '1')

const canEdit = isDataStewardAdmin()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof OrganisationEditor> | null>(null)

async function saveOrganisation() {
  if (!editor.value) return
  saving.value = true
  try {
    if (await editor.value.saveOrganisation()) editMode.value = false
  } finally {
    saving.value = false
  }
}

function cancelEdit() {
  editor.value?.cancelEdits()
  editMode.value = false
}

async function onSaved() {
  if (!org.value) return
  org.value = await organisationService.getOrganisation(org.value.uuid)
  toast.add({ severity: 'success', summary: 'Organisation saved', life: 3000 })
}

const typeName = computed(() => {
  if (!org.value) return ''
  const t = organisationTypes.value.find((ot) => ot.id === org.value!.type)
  return t?.organisationType ?? String(org.value.type)
})

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const o = await organisationService.getOrganisation(uuid)
    org.value = o
    parentOrganisations.value = await organisationService.getParentOrganisations(uuid, o.isService === '1')

    if (o.isService !== '1') {
      const [addrs, regs, dpas, dsasPub, dsasSub, svcs, children, types] = await Promise.all([
        organisationService.getAddressesForOrganisation(uuid),
        organisationService.getRegionsForOrganisation(uuid),
        organisationService.getDpasPublishing(uuid),
        organisationService.getDsasPublishing(uuid),
        organisationService.getDsasSubscribing(uuid),
        organisationService.getServicesForOrganisation(uuid),
        organisationService.getChildOrganisations(uuid),
        organisationTypes.value.length ? organisationTypes.value : organisationService.getOrganisationTypes(),
      ])
      addresses.value = addrs
      regions.value = regs
      dpaPublishing.value = dpas
      dsaPublishing.value = dsasPub
      dsaSubscribing.value = dsasSub
      services.value = svcs
      childOrganisations.value = children
      organisationTypes.value = types
    }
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
      regions.value = await organisationService.getRegionsForOrganisation(uuid)
      break
    case 'parentOrganisations':
      parentOrganisations.value = await organisationService.getParentOrganisations(uuid, isService.value)
      break
    case 'childOrganisations':
      childOrganisations.value = await organisationService.getChildOrganisations(uuid)
      break
    case 'services':
      services.value = await organisationService.getServicesForOrganisation(uuid)
      break
    case 'dpaPublishing':
      dpaPublishing.value = await organisationService.getDpasPublishing(uuid)
      break
    case 'dsaPublishing':
      dsaPublishing.value = await organisationService.getDsasPublishing(uuid)
      break
    case 'dsaSubscribing':
      dsaSubscribing.value = await organisationService.getDsasSubscribing(uuid)
      break
  }
}

// Helper to update mappings via API
async function updateMappings(updates: {
  regions?: Record<string, string>
  parentOrganisations?: Record<string, string>
  childOrganisations?: Record<string, string>
  services?: Record<string, string>
  dpaPublishing?: Record<string, string>
  dsaPublishing?: Record<string, string>
  dsaSubscribing?: Record<string, string>
}) {
  if (!org.value) return
  const payload: any = {
    uuid: org.value.uuid,
    name: org.value.name,
    type: org.value.type,
    isService: org.value.isService,
    ...updates,
  }
  try {
    await organisationService.updateOrganisationMappings(payload)
  } catch (err) {
    console.error('Failed to update organisation mappings', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'organisations'), life: 5000 })
    throw err
  }
}

// Regions handlers
async function addRegions(regionsList: JsonRegion[]) {
  if (!org.value) return
  const currentMap = toMap(regions.value)
  for (const r of regionsList) {
    currentMap[r.uuid] = r.name
  }
  await updateMappings({ regions: currentMap })
  await reloadRelationship('regions', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${regionsList.length} region(s) linked.`, life: 3000 })
}

async function removeRegions(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(regions.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ regions: currentMap })
  await reloadRelationship('regions', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} region(s) unlinked.`, life: 3000 })
}

// Parent organisations handlers
async function addParentOrganisations(orgs: JsonOrganisation[]) {
  if (!org.value) return
  const currentMap = toMap(parentOrganisations.value)
  for (const o of orgs) {
    currentMap[o.uuid] = o.name
  }
  await updateMappings({ parentOrganisations: currentMap })
  await reloadRelationship('parentOrganisations', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${orgs.length} parent organisation(s) linked.`, life: 3000 })
}

async function removeParentOrganisations(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(parentOrganisations.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ parentOrganisations: currentMap })
  await reloadRelationship('parentOrganisations', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} parent organisation(s) unlinked.`, life: 3000 })
}

// Child organisations handlers
async function addChildOrganisations(orgs: JsonOrganisation[]) {
  if (!org.value) return
  const currentMap = toMap(childOrganisations.value)
  for (const o of orgs) {
    currentMap[o.uuid] = o.name
  }
  await updateMappings({ childOrganisations: currentMap })
  await reloadRelationship('childOrganisations', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${orgs.length} child organisation(s) linked.`, life: 3000 })
}

async function removeChildOrganisations(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(childOrganisations.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ childOrganisations: currentMap })
  await reloadRelationship('childOrganisations', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} child organisation(s) unlinked.`, life: 3000 })
}

// Services handlers
async function addServices(orgs: JsonOrganisation[]) {
  if (!org.value) return
  const currentMap = toMap(services.value)
  for (const o of orgs) {
    currentMap[o.uuid] = o.name
  }
  await updateMappings({ services: currentMap })
  await reloadRelationship('services', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${orgs.length} service(s) linked.`, life: 3000 })
}

async function removeServices(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(services.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ services: currentMap })
  await reloadRelationship('services', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} service(s) unlinked.`, life: 3000 })
}

// DPA publishing handlers
async function addDpaPublishing(dpas: JsonDPA[]) {
  if (!org.value) return
  const currentMap = toMap(dpaPublishing.value)
  for (const dpa of dpas) {
    currentMap[dpa.uuid] = dpa.name
  }
  await updateMappings({ dpaPublishing: currentMap })
  await reloadRelationship('dpaPublishing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dpas.length} DPA(s) linked.`, life: 3000 })
}

async function removeDpaPublishing(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(dpaPublishing.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ dpaPublishing: currentMap })
  await reloadRelationship('dpaPublishing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} DPA(s) unlinked.`, life: 3000 })
}

// DSA publishing handlers
async function addDsaPublishing(dsas: JsonDSA[]) {
  if (!org.value) return
  const currentMap = toMap(dsaPublishing.value)
  for (const dsa of dsas) {
    currentMap[dsa.uuid] = dsa.name
  }
  await updateMappings({ dsaPublishing: currentMap })
  await reloadRelationship('dsaPublishing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dsas.length} DSA(s) linked.`, life: 3000 })
}

async function removeDsaPublishing(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(dsaPublishing.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ dsaPublishing: currentMap })
  await reloadRelationship('dsaPublishing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} DSA(s) unlinked.`, life: 3000 })
}

// DSA subscribing handlers
async function addDsaSubscribing(dsas: JsonDSA[]) {
  if (!org.value) return
  const currentMap = toMap(dsaSubscribing.value)
  for (const dsa of dsas) {
    currentMap[dsa.uuid] = dsa.name
  }
  await updateMappings({ dsaSubscribing: currentMap })
  await reloadRelationship('dsaSubscribing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Added', detail: `${dsas.length} DSA(s) linked.`, life: 3000 })
}

async function removeDsaSubscribing(uuids: string[]) {
  if (!org.value) return
  const currentMap = toMap(dsaSubscribing.value)
  for (const uuid of uuids) {
    delete currentMap[uuid]
  }
  await updateMappings({ dsaSubscribing: currentMap })
  await reloadRelationship('dsaSubscribing', org.value.uuid)
  toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} DSA(s) unlinked.`, life: 3000 })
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
