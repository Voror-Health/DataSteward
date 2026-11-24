<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Project/ProjectDetails.vue. The pencil puts ProjectEditor into edit mode
  (POST /project); the relationship tabs add/remove through POST /project/updateMappings. Both are shown
  only to project admins (canEditProjects); the API enforces the same rule (403). Every tab reuses a real
  component (DsaTable/CohortTable/DataSetTable/PublisherTable/SubscriberTable/DocumentTable). "Authority to
  share" lists the users assigned to the project (GET /project/usersAssigned; assignments are made on the Users
  page). The original's "Extract technical details" and "Scheduler" tabs are not ported yet.
-->
<template>
  <Card v-if="!loading && project" role="main" :aria-label="title" class="dsm-full-height-card dsm-details-view">
    <template #header>
      <div style="display: flex; flex-direction: row; justify-content: space-between">
        <PageHeader :searching="loading" icon="fa-solid fa-folder-tree" :title="title" :subtitle="project.name" />
        <div v-if="canEdit" style="display:flex; align-items:center">
          <Button v-if="!editMode" text icon="fa-solid fa-pencil" aria-label="Edit project" @click="editMode = true" />
          <template v-else>
            <Button text icon="fa-solid fa-circle-check" aria-label="Save project" :loading="saving" @click="saveProject" />
            <Button text icon="fa-solid fa-circle-xmark" aria-label="Cancel editing" @click="cancelEdit" />
          </template>
        </div>
      </div>
    </template>
    <template #content>
      <div>
        <ProjectEditor ref="editor" :project="project" :editable="editMode" @project-saved="onSaved" />
        <div style="margin-top: 2vh">
          <TabView style="width: 100%" scrollable>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Sharing agreements</span>
                  <Badge :value="dsas.length || ''" :class="dsas.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DsaTable :dsas="dsas" subset :can-edit="canEdit" @add-dsas="(l) => addTo('dsas', l)" @remove-dsas="(u) => removeFrom('dsas', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Publishers</span>
                  <Badge :value="publishers.length || ''" :class="publishers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <PublisherTable :publishers="publishers" :can-edit="canEdit" @add-publishers="(l) => addTo('publishers', l)" @remove-publishers="(u) => removeFrom('publishers', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Subscribers</span>
                  <Badge :value="subscribers.length || ''" :class="subscribers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <SubscriberTable :subscribers="subscribers" :can-edit="canEdit" @add-subscribers="(l) => addTo('subscribers', l)" @remove-subscribers="(u) => removeFrom('subscribers', u)" />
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
                  <span class="tab-title">Authority to share</span>
                  <Badge :value="assignedUsers.length || ''" :class="assignedUsers.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DataTable :value="assignedUsers" paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" data-key="id">
                <Column header="User" sortable sort-field="userLabel">
                  <template #body="{ data }">{{ data.userLabel ?? 'unknown user (' + data.userId + ')' }}</template>
                </Column>
                <Column field="userName" header="User name" sortable />
                <Column field="organisationName" header="Organisation" sortable />
              </DataTable>
              <p class="hint">Users are assigned to projects on the Users page.</p>
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Cohorts</span>
                  <Badge :value="cohorts.length || ''" :class="cohorts.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <CohortTable :cohorts="cohorts" subset :can-edit="canEdit" @add-cohorts="(l) => addTo('cohorts', l)" @remove-cohorts="(u) => removeFrom('cohorts', u)" />
            </TabPanel>
            <TabPanel>
              <template #header>
                <div class="tab-header-wrapper">
                  <span class="tab-title">Data sets</span>
                  <Badge :value="dataSets.length || ''" :class="dataSets.length ? 'badge-with-value' : 'badge-dot'" />
                </div>
              </template>
              <DataSetTable :data-sets="dataSets" subset :can-edit="canEdit" @add-data-sets="(l) => addTo('dataSets', l)" @remove-data-sets="(u) => removeFrom('dataSets', u)" />
            </TabPanel>
          </TabView>
        </div>
      </div>
    </template>
  </Card>
  <p v-else-if="!loading">Project not found.</p>
</template>

<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Card from 'primevue/card'
import TabView from 'primevue/tabview'
import TabPanel from 'primevue/tabpanel'
import Badge from 'primevue/badge'
import PageHeader from '@/components/PageHeader.vue'
import ProjectEditor from '@/components/dsm/ProjectEditor.vue'
import DsaTable from '@/components/dsm/DsaTable.vue'
import CohortTable from '@/components/dsm/CohortTable.vue'
import DataSetTable from '@/components/dsm/DataSetTable.vue'
import PublisherTable from '@/components/dsm/PublisherTable.vue'
import SubscriberTable from '@/components/dsm/SubscriberTable.vue'
import DocumentTable from '@/components/dsm/DocumentTable.vue'
import * as projectService from '@/services/project.service'
import { useAttachments } from '@/services/useAttachments'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import { getUsersAssignedToProject, type UserProject } from '@/services/userManager'
import type { JsonProject, ProjectMappings } from '@/services/project.service'
import type { JsonDSA } from '@/services/dsa.service'
import type { JsonDocumentation } from '@/services/dsa.service'
import type { JsonCohort } from '@/services/cohort.service'
import type { JsonDataSet } from '@/services/dataset.service'
import type { JsonOrganisation } from '@/services/organisation.service'

const route = useRoute()
const title = 'Project details'

const project = ref<JsonProject | null>(null)
const dsas = ref<JsonDSA[]>([])
const publishers = ref<JsonOrganisation[]>([])
const subscribers = ref<JsonOrganisation[]>([])
const documents = ref<JsonDocumentation[]>([])
const cohorts = ref<JsonCohort[]>([])
const dataSets = ref<JsonDataSet[]>([])
const loading = ref(true)
const assignedUsers = ref<UserProject[]>([])

// Purposes / benefits / documents tabs (admins): each change is saved at once.
const { addDoc, removeDocs } = useAttachments('project', 'projects', () => project.value?.uuid, {
  documents: { list: documents, reload: projectService.getProjectDocuments },
})
const toast = useToast()
const canEdit = projectService.canEditProjects()
const editMode = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof ProjectEditor> | null>(null)

async function saveProject() {
  if (!editor.value) return
  saving.value = true
  try {
    if (await editor.value.saveProject()) editMode.value = false
  } finally {
    saving.value = false
  }
}

function cancelEdit() {
  editor.value?.cancelEdits()
  editMode.value = false
}

async function onSaved(uuid: string) {
  project.value = await projectService.getProject(uuid)
}

type Relationship = keyof ProjectMappings
const lists = { publishers, subscribers, dsas, cohorts, dataSets } as const
const labels: Record<Relationship, string> = {
  publishers: 'publisher', subscribers: 'subscriber', dsas: 'sharing agreement', cohorts: 'cohort', dataSets: 'data set',
}
const reloaders: Record<Relationship, (uuid: string) => Promise<any[]>> = {
  publishers: projectService.getProjectPublishers,
  subscribers: projectService.getProjectSubscribers,
  dsas: projectService.getProjectDsas,
  cohorts: projectService.getProjectCohorts,
  dataSets: projectService.getProjectDataSets,
}

function toMap(items: { uuid: string; name: string }[]): Record<string, string> {
  const map: Record<string, string> = {}
  for (const item of items) map[item.uuid] = item.name
  return map
}

/** Sends the whole new list for one relationship (the API replaces it), then reloads that tab. */
async function saveRelationship(kind: Relationship, map: Record<string, string>, verb: string, count: number) {
  if (!project.value) return
  const uuid = project.value.uuid
  try {
    await projectService.updateProjectMappings(uuid, { [kind]: map })
    toast.add({ severity: 'success', summary: verb, detail: `${count} ${labels[kind]}(s) ${verb === 'Added' ? 'linked' : 'unlinked'}.`, life: 3000 })
  } catch (err: any) {
    console.error('Failed to update project mappings', err)
    const detail = err?.response?.status === 403 ? 'Only DataSteward admins can edit projects.' : 'The change was not saved.'
    toast.add({ severity: 'error', summary: 'Not saved', detail, life: 5000 })
  }
  ;(lists[kind] as any).value = await reloaders[kind](uuid)
}

async function addTo(kind: Relationship, added: { uuid: string; name: string }[]) {
  const map = toMap(lists[kind].value as any)
  for (const item of added) map[item.uuid] = item.name
  await saveRelationship(kind, map, 'Added', added.length)
}

async function removeFrom(kind: Relationship, uuids: string[]) {
  const map = toMap(lists[kind].value as any)
  for (const u of uuids) delete map[u]
  await saveRelationship(kind, map, 'Removed', uuids.length)
}

async function load(uuid: string) {
  loading.value = true
  editMode.value = false
  try {
    const [p, dsaList, pubs, subs, docs, coh, ds] = await Promise.all([
      projectService.getProject(uuid),
      projectService.getProjectDsas(uuid),
      projectService.getProjectPublishers(uuid),
      projectService.getProjectSubscribers(uuid),
      projectService.getProjectDocuments(uuid),
      projectService.getProjectCohorts(uuid),
      projectService.getProjectDataSets(uuid),
    ])
    project.value = p
    dsas.value = dsaList
    publishers.value = pubs
    subscribers.value = subs
    documents.value = docs
    cohorts.value = coh
    dataSets.value = ds
  } finally {
    loading.value = false
  }
  try {
    assignedUsers.value = await getUsersAssignedToProject(uuid)
  } catch (err) {
    console.error('Could not load the users assigned to the project', err)
    assignedUsers.value = []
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
.hint {
  font-size: 0.85rem;
  opacity: 0.75;
}
</style>
