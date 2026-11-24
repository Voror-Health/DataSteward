<!--
  Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Project/Projects.vue.
  "Add project" (project admins only, as legacy) opens ProjectEditor in a dialog; after POST /project it goes to
  the new project's details, where publishers, subscribers etc. are added.
-->
<template>
  <Card role="main" aria-label="Projects" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0; justify-content: space-between; align-items: center">
        <PageHeader :searching="updatingData" icon="fa-solid fa-folder-tree" title="Projects"
          subtitle="The detailed configuration of a specific use case of a data sharing agreement" />
        <Button v-if="canEdit" text icon="fa-solid fa-plus" label="Add project" @click="openAdd" />
      </div>
    </template>
    <template #content>
      <ProjectTable :projects="projects" :can-edit="canEdit" @reload="load" />
    </template>
  </Card>

  <Dialog v-model:visible="showAddDialog" modal :closable="true" header="Add project" class="dsm-fixed-dialog" style="width: min(1000px, 95vw)">
    <ProjectEditor ref="editor" :project="null" @project-saved="onCreated" />
    <template #footer>
      <Button text label="Cancel" @click="showAddDialog = false" />
      <Button label="Save project" :loading="saving" @click="save" />
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import Card from 'primevue/card'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import PageHeader from '@/components/PageHeader.vue'
import ProjectTable from '@/components/dsm/ProjectTable.vue'
import ProjectEditor from '@/components/dsm/ProjectEditor.vue'
import * as projectService from '@/services/project.service'
import type { JsonProject } from '@/services/project.service'

const router = useRouter()
const projects = ref<JsonProject[]>([])
const updatingData = ref(false)
const canEdit = projectService.canEditProjects()
const showAddDialog = ref(false)
const saving = ref(false)
const editor = ref<InstanceType<typeof ProjectEditor> | null>(null)

function openAdd() {
  showAddDialog.value = true
  editor.value?.cancelEdits()
}

async function save() {
  if (!editor.value) return
  saving.value = true
  try {
    await editor.value.saveProject()
  } finally {
    saving.value = false
  }
}

function onCreated(uuid: string) {
  showAddDialog.value = false
  router.push({ name: 'ProjectDetails', params: { uuid } })
}

async function load() {
  updatingData.value = true
  try {
    projects.value = await projectService.getAllProjects()
  } finally {
    updatingData.value = false
  }
}

onMounted(load)
</script>
