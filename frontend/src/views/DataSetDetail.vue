<!--
  Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Dataset/DataSetDetails.vue. As the original, the
  pencil puts the details form (ItemEditor: name, description, technical definition) into edit mode (POST /dataSet with
  the uuid), and every tab can add/remove links (POST /dataSet/updateMappings: the data set is the child of its DPAs, DSAs,
  projects and regions). The pencil and the add/remove buttons are shown only to DataSteward admins (isDataStewardAdmin);
  the API enforces the same rule (403).
-->
<template>
  <Card v-if="!loading && item" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-layer-group" :title="title" :subtitle="item.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit data set" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save data set" :loading="saving" @click="saveItem" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <ItemEditor ref="editor" :item="item" kind="dataSet" label="data set" :editable="editMode" @item-updated="onSaved" />
        <div style="margin-top: 2vh">
          <TabView style="width: 100%" scrollable>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Processing agreements</span>
                  <Badge :value="dpas.length || ''" :class="dpas.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DpaTable :dpas="dpas" subset :can-edit="canEdit" @add-dpas="(l) => add('dpas', l)" @remove-dpas="(u) => remove('dpas', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Sharing agreements</span>
                  <Badge :value="dsas.length || ''" :class="dsas.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DsaTable :dsas="dsas" subset :can-edit="canEdit" @add-dsas="(l) => add('dsas', l)" @remove-dsas="(u) => remove('dsas', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Projects</span>
                  <Badge :value="projects.length || ''" :class="projects.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <ProjectTable :projects="projects" subset :can-edit="canEdit" @add-projects="(l) => add('projects', l)" @remove-projects="(u) => remove('projects', u)" />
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
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Data set not found.</p>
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
import DsaTable from '@/components/dsm/DsaTable.vue'
import DpaTable from '@/components/dsm/DpaTable.vue'
import ProjectTable from '@/components/dsm/ProjectTable.vue'
import ItemEditor from '@/components/dsm/ItemEditor.vue'
import * as service from '@/services/dataset.service'
import type { JsonDataSet } from '@/services/dataset.service'
import { isDataStewardAdmin, writeErrorDetail } from '@/services/admin'
import { updateMappings } from '@/services/writes'

const route = useRoute()
const toast = useToast()
const title = 'Data set details'

const item = ref<JsonDataSet | null>(null)
type Named = { uuid: string; name: string }
const dpas = ref<Named[]>([])
const dsas = ref<Named[]>([])
const projects = ref<Named[]>([])
const regions = ref<Named[]>([])
const loading = ref(true)

const canEdit = isDataStewardAdmin()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof ItemEditor> | null>(null)

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const [it, dpaList, dsaList, projs, regs] = await Promise.all([
      service.getDataSet(uuid),
      service.getDataSetDpas(uuid),
      service.getDataSetDsas(uuid),
      service.getDataSetProjects(uuid),
      service.getDataSetRegions(uuid),
    ])
    item.value = it
    dpas.value = dpaList
    dsas.value = dsaList
    projects.value = projs
    regions.value = regs
  } finally {
    loading.value = false
  }
}

async function saveItem() {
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
  if (!item.value) return
  item.value = await service.getDataSet(item.value.uuid)
  toast.add({ severity: 'success', summary: 'Data set saved', life: 3000 })
}

// ---- tabs: POST /dataSet/updateMappings with the whole new list for one relationship

type Relationship = 'dpas' | 'dsas' | 'projects' | 'regions'
const relationships: Record<Relationship, { items: { value: Named[] }; reload: (uuid: string) => Promise<Named[]>; label: string }> = {
  dpas: { items: dpas, reload: service.getDataSetDpas, label: 'processing agreement(s)' },
  dsas: { items: dsas, reload: service.getDataSetDsas, label: 'sharing agreement(s)' },
  projects: { items: projects, reload: service.getDataSetProjects, label: 'project(s)' },
  regions: { items: regions, reload: service.getDataSetRegions, label: 'region(s)' },
}

function toMap(items: Named[]): Record<string, string> {
  const map: Record<string, string> = {}
  for (const i of items) map[i.uuid] = i.name
  return map
}

async function save(type: Relationship, map: Record<string, string>) {
  if (!item.value) return false
  try {
    await updateMappings('dataSet', { uuid: item.value.uuid, [type]: map })
  } catch (err) {
    console.error('Failed to update data set links', err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, 'data sets'), life: 5000 })
    return false
  }
  relationships[type].items.value = await relationships[type].reload(item.value.uuid)
  return true
}

async function add(type: Relationship, list: Named[]) {
  const map = toMap(relationships[type].items.value)
  for (const i of list) map[i.uuid] = i.name
  if (await save(type, map)) {
    toast.add({ severity: 'success', summary: 'Added', detail: `${list.length} ${relationships[type].label} linked.`, life: 3000 })
  }
}

async function remove(type: Relationship, uuids: string[]) {
  const map = toMap(relationships[type].items.value)
  for (const u of uuids) delete map[u]
  if (await save(type, map)) {
    toast.add({ severity: 'success', summary: 'Removed', detail: `${uuids.length} ${relationships[type].label} unlinked.`, life: 3000 })
  }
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
