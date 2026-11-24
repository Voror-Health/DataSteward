<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/DSA/DataSharingDetails.vue. As the original, the pencil puts DsaEditor into edit
  mode (POST /dsa with the uuid) and the region, publisher, subscriber, cohort and data set tabs can add/remove
  (POST /dsa/updateMappings). Projects are linked from the project page. The pencil and the add/remove buttons are
  shown only to DataSteward admins (isDataStewardAdmin), and the API enforces the same rule (403).
-->
<template>
  <Card v-if="!loading && dsa" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-file-export" :title="title" :subtitle="dsa.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit sharing agreement" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save sharing agreement" :loading="saving" @click="saveDsa" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <div class="subtitle">
          <Tag :severity="isActive ? 'success' : 'danger'" :value="statusName" />
          <span v-if="dsa.startDate || dsa.endDate">{{ formatDate(dsa.startDate) }} &ndash; {{ formatDate(dsa.endDate) }}</span>
        </div>
        <DsaEditor ref="editor" :dsa="dsa" :editable="editMode" @dsa-updated="onSaved" />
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
              <RegionTable :regions="regions" subset :can-edit="canEdit" @add-regions="(l) => add('regions', l)" @remove-regions="(u) => remove('regions', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Projects</span>
                  <Badge :value="projects.length || ''" :class="projects.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <ProjectTable :projects="projects" subset />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Publishers</span>
                  <Badge :value="publishers.length || ''" :class="publishers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <PublisherTable :publishers="publishers" :can-edit="canEdit" @add-publishers="(l) => add('publishers', l)" @remove-publishers="(u) => remove('publishers', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Subscribers</span>
                  <Badge :value="subscribers.length || ''" :class="subscribers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <SubscriberTable :subscribers="subscribers" :can-edit="canEdit" @add-subscribers="(l) => add('subscribers', l)" @remove-subscribers="(u) => remove('subscribers', u)" />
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
              <CohortTable :cohorts="cohorts" subset :can-edit="canEdit" @add-cohorts="(l) => add('cohorts', l)" @remove-cohorts="(u) => remove('cohorts', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Data sets</span>
                  <Badge :value="dataSets.length || ''" :class="dataSets.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DataSetTable :data-sets="dataSets" subset :can-edit="canEdit" @add-data-sets="(l) => add('dataSets', l)" @remove-data-sets="(u) => remove('dataSets', u)" />
            </TabPanel>
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Data sharing agreement not found.</p>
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
import ProjectTable from '@/components/dsm/ProjectTable.vue'
import CohortTable from '@/components/dsm/CohortTable.vue'
import DataSetTable from '@/components/dsm/DataSetTable.vue'
import BasicTable from '@/components/dsm/BasicTable.vue'
import PublisherTable from '@/components/dsm/PublisherTable.vue'
import SubscriberTable from '@/components/dsm/SubscriberTable.vue'
import DocumentTable from '@/components/dsm/DocumentTable.vue'
import DsaEditor from '@/components/dsm/DsaEditor.vue'
import { isDataStewardAdmin, writeErrorDetail } from '@/services/admin'
import { agreementStatusOptions } from '@/services/dsa.service'
import * as dsaService from '@/services/dsa.service'
import { useAttachments } from '@/services/useAttachments'
import type { JsonDSA, JsonPurpose, JsonDocumentation } from '@/services/dsa.service'
import type { JsonRegion } from '@/services/region.service'
import type { JsonProject } from '@/services/project.service'
import type { JsonCohort } from '@/services/cohort.service'
import type { JsonDataSet } from '@/services/dataset.service'
import type { JsonOrganisation } from '@/services/organisation.service'

const route = useRoute()
const toast = useToast()
const title = 'Data sharing agreement details'

const dsa = ref<JsonDSA | null>(null)
const purposes = ref<JsonPurpose[]>([])
const benefits = ref<JsonPurpose[]>([])
const regions = ref<JsonRegion[]>([])
const publishers = ref<JsonOrganisation[]>([])
const subscribers = ref<JsonOrganisation[]>([])
const projects = ref<JsonProject[]>([])
const documents = ref<JsonDocumentation[]>([])
const cohorts = ref<JsonCohort[]>([])
const dataSets = ref<JsonDataSet[]>([])
const loading = ref(true)

// Purposes / benefits / documents tabs (admins): each change is saved at once.
const { savePurposes, addDoc, removeDocs } = useAttachments('dsa', 'sharing agreements', () => dsa.value?.uuid, {
  purposes: { list: purposes, reload: dsaService.getDsaPurposes },
  benefits: { list: benefits, reload: dsaService.getDsaBenefits },
  documents: { list: documents, reload: dsaService.getDsaDocuments },
})

const canEdit = isDataStewardAdmin()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof DsaEditor> | null>(null)

const isActive = computed(() => dsa.value?.dsaStatusId === 0)
const statusName = computed(
  () => agreementStatusOptions.find((o) => o.num === dsa.value?.dsaStatusId)?.name ?? 'Unknown status',
)

function formatDate(d?: string) {
  if (!d) return '…'
  const [y, m, day] = d.split('-')
  return `${day}/${m}/${y}`
}

async function saveDsa() {
  if (!editor.value) return
  saving.value = true
  try {
    if (await editor.value.saveDsa()) editMode.value = false
  } finally {
    saving.value = false
  }
}

function cancelEdit() {
  editor.value?.cancelEdits()
  editMode.value = false
}

async function onSaved() {
  if (!dsa.value) return
  dsa.value = await dsaService.getDsa(dsa.value.uuid)
  toast.add({ severity: 'success', summary: 'Sharing agreement saved', life: 3000 })
}

// ---- relationship tabs: POST /dsa/updateMappings with the whole new list for one relationship

type Relationship = 'regions' | 'publishers' | 'subscribers' | 'cohorts' | 'dataSets'
type Named = { uuid: string; name: string }

const relationships: Record<Relationship, { items: { value: Named[] }; reload: (uuid: string) => Promise<Named[]>; label: string }> = {
  regions: { items: regions, reload: dsaService.getDsaRegions, label: 'region(s)' },
  publishers: { items: publishers, reload: dsaService.getDsaPublishers, label: 'publisher(s)' },
  subscribers: { items: subscribers, reload: dsaService.getDsaSubscribers, label: 'subscriber(s)' },
  cohorts: { items: cohorts, reload: dsaService.getDsaCohorts, label: 'cohort(s)' },
  dataSets: { items: dataSets, reload: dsaService.getDsaDataSets, label: 'data set(s)' },
}

function toMap(items: Named[]): Record<string, string> {
  const map: Record<string, string> = {}
  for (const item of items) map[item.uuid] = item.name
  return map
}

async function saveRelationship(type: Relationship, map: Record<string, string>) {
  if (!dsa.value) return false
  const rel = relationships[type]
  try {
    await dsaService.updateDsaMappings({ uuid: dsa.value.uuid, name: dsa.value.name, [type]: map })
  } catch (err) {
    console.error('Failed to update DSA mappings', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'sharing agreements'), life: 5000 })
    return false
  }
  rel.items.value = await rel.reload(dsa.value.uuid)
  return true
}

async function add(type: Relationship, list: Named[]) {
  const map = toMap(relationships[type].items.value)
  for (const item of list) map[item.uuid] = item.name
  if (await saveRelationship(type, map)) {
    toast.add({ severity: 'success', summary: 'Added', detail: `${list.length} ${relationships[type].label} linked.`, life: 3000 })
  }
}

async function remove(type: Relationship, uuids: string[]) {
  const map = toMap(relationships[type].items.value)
  for (const uuid of uuids) delete map[uuid]
  if (await saveRelationship(type, map)) {
    toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} ${relationships[type].label} unlinked.`, life: 3000 })
  }
}

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const [d, purp, ben, regs, pubs, subs, projs, docs, coh, ds] = await Promise.all([
      dsaService.getDsa(uuid),
      dsaService.getDsaPurposes(uuid),
      dsaService.getDsaBenefits(uuid),
      dsaService.getDsaRegions(uuid),
      dsaService.getDsaPublishers(uuid),
      dsaService.getDsaSubscribers(uuid),
      dsaService.getDsaProjects(uuid),
      dsaService.getDsaDocuments(uuid),
      dsaService.getDsaCohorts(uuid),
      dsaService.getDsaDataSets(uuid),
    ])
    dsa.value = d
    purposes.value = purp
    benefits.value = ben
    regions.value = regs
    publishers.value = pubs
    subscribers.value = subs
    projects.value = projs
    documents.value = docs
    cohorts.value = coh
    dataSets.value = ds
  } finally {
    loading.value = false
  }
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
