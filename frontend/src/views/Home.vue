<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import Card from 'primevue/card'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import PageHeader from '@/components/PageHeader.vue'
import * as orgService from '@/services/organisation.service'
import * as dpaService from '@/services/dpa.service'
import * as dsaService from '@/services/dsa.service'
import * as projectService from '@/services/project.service'
import CasdoorService from '@/services/casdoor'

const router = useRouter()
const loading = ref(true)
const publishingDpas = ref<any[]>([])
const publishingDsas = ref<any[]>([])
const subscribingDsas = ref<any[]>([])
const publishingProjects = ref<any[]>([])
const expandedDpas = ref<any[]>([])
const expandedPublishingDsas = ref<any[]>([])
const expandedSubscribingDsas = ref<any[]>([])
const expandedProjects = ref<any[]>([])

async function loadData() {
  loading.value = true
  try {
    const orgUuid = CasdoorService.GetOrgUuid()
    if (!orgUuid) {
      return
    }
    const [dpas, pubDsas, subDsas, projects] = await Promise.all([
      orgService.getDpasPublishing(orgUuid).catch(() => []),
      orgService.getDsasPublishing(orgUuid).catch(() => []),
      orgService.getDsasSubscribing(orgUuid).catch(() => []),
      orgService.getProjectsPublishing(orgUuid).catch(() => []),
    ])
    publishingDpas.value = dpas
    publishingDsas.value = pubDsas
    subscribingDsas.value = subDsas
    publishingProjects.value = projects
  } finally {
    loading.value = false
  }
}

function openDpa(uuid: string) {
  router.push({ name: 'DataProcessingDetails', params: { uuid } })
}
function openDsa(uuid: string) {
  router.push({ name: 'DataSharingDetails', params: { uuid } })
}
function openProject(uuid: string) {
  router.push({ name: 'ProjectDetails', params: { uuid } })
}

onMounted(() => loadData())
</script>

<template>
  <div v-show="!loading" class="my-sharing-layout">
    <div class="ms-column ms-left-col">
      <Card class="ms-card" role="main" aria-label="Processing agreements">
        <template #header>
          <div style="display:flex; flex-shrink: 0">
            <PageHeader :searching="loading" icon="fa-solid fa-file-import" title="Processing agreements"
              subtitle="Processing agreements publishing to" />
          </div>
        </template>
        <template #content>
          <div class="ms-table-wrapper">
            <DataTable v-if="publishingDpas.length > 0" :value="publishingDpas" v-model:expanded-rows="expandedDpas"
              paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" :global-filter-fields="['name']" scrollable
              scroll-height="flex" class="ms-flex-table">
              <Column field="name" sortable header="Name" style="width:90%">
                <template #body="{ data }">
                  <Button class="clickableColumn" text @click="openDpa(data.uuid)">{{ data.name }}</Button>
                </template>
              </Column>
              <Column expander />
              <template #expansion="{ data }">
                <div style="display:flex">
                  <div style="display:inline; padding-right:10%">
                    <p>Description: <b>{{ data.description }}</b></p>
                  </div>
                </div>
              </template>
            </DataTable>
            <div v-else>
              <h4>No data processing agreements found</h4>
            </div>
          </div>
        </template>
      </Card>

      <Card class="ms-card" role="main" aria-label="Projects">
        <template #header>
          <div style="display:flex; flex-shrink: 0">
            <PageHeader :searching="false" icon="fa-solid fa-folder-tree" title="Projects"
              subtitle="Projects publishing to" />
          </div>
        </template>
        <template #content>
          <div class="ms-table-wrapper">
            <DataTable v-if="publishingProjects.length > 0" :value="publishingProjects"
              v-model:expanded-rows="expandedProjects" paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]"
              :global-filter-fields="['name']" scrollable scroll-height="flex" class="ms-flex-table">
              <Column field="name" sortable header="Name" style="width:90%">
                <template #body="{ data }">
                  <Button class="clickableColumn" text @click="openProject(data.uuid)">{{ data.name }}</Button>
                </template>
              </Column>
              <Column expander />
              <template #expansion="{ data }">
                <div style="display:flex">
                  <div style="display:inline; padding-right:10%">
                    <p>Description: <b>{{ data.description }}</b></p>
                  </div>
                </div>
              </template>
            </DataTable>
            <div v-else>
              <h4>No projects found</h4>
            </div>
          </div>
        </template>
      </Card>
    </div>

    <Card class="ms-column ms-right-col" role="main" aria-label="Sharing agreements">
      <template #header>
        <div style="display:flex; flex-shrink: 0">
          <PageHeader :searching="false" icon="fa-solid fa-file-export" title="Sharing agreements"
            subtitle="Sharing agreements publishing and subscribing to" />
        </div>
      </template>
      <template #content>
        <div class="ms-split-content">
          <div class="ms-split-pane">
            <h4 style="flex: 0 0 auto; margin: 5px 0">Publishing to</h4>
            <DataTable v-if="publishingDsas.length > 0" :value="publishingDsas"
              v-model:expanded-rows="expandedPublishingDsas" paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]"
              :global-filter-fields="['name']" scrollable scroll-height="flex" class="ms-flex-table">
              <Column field="name" sortable header="Name" style="width:90%">
                <template #body="{ data }">
                  <Button class="clickableColumn" text @click="openDsa(data.uuid)">{{ data.name }}</Button>
                </template>
              </Column>
              <Column expander />
              <template #expansion="{ data }">
                <div style="display:flex">
                  <div style="display:inline; padding-right:10%">
                    <p>Description: <b>{{ data.description }}</b></p>
                  </div>
                </div>
              </template>
            </DataTable>
            <div v-else>
              <h4>No publishing to sharing agreements found</h4>
            </div>
          </div>

          <div class="ms-split-pane">
            <h4 style="flex: 0 0 auto; margin: 5px 0">Subscribing to</h4>
            <DataTable v-if="subscribingDsas.length > 0" :value="subscribingDsas"
              v-model:expanded-rows="expandedSubscribingDsas" paginator :rows="5"
              :rows-per-page-options="[5, 10, 20, 50]" :global-filter-fields="['name']" scrollable scroll-height="flex"
              class="ms-flex-table">
              <Column field="name" sortable header="Name" style="width:90%">
                <template #body="{ data }">
                  <Button class="clickableColumn" text @click="openDsa(data.uuid)">{{ data.name }}</Button>
                </template>
              </Column>
              <Column expander />
              <template #expansion="{ data }">
                <div style="display:flex">
                  <div style="display:inline; padding-right:10%">
                    <p>Description: <b>{{ data.description }}</b></p>
                  </div>
                </div>
              </template>
            </DataTable>
            <div v-else>
              <h4>No subscribing to sharing agreements found</h4>
            </div>
          </div>
        </div>
      </template>
    </Card>
  </div>
</template>

<style scoped>
.clickableColumn {
  margin-left: -1rem;
}

.my-sharing-layout {
  display: flex;
  justify-content: space-between;
  flex: 1;
  height: 100%;
  overflow: hidden;
  gap: 10px;
}

.ms-column {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
}

.ms-left-col {
  width: 49%;
  gap: 8px;
}

.ms-right-col {
  width: 49%;
}

.ms-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

:deep(.p-card-body) {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

:deep(.p-card-content) {
  flex: 1 1 auto;
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  padding-bottom: 0;
}

.ms-table-wrapper,
.ms-split-content {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
}

.ms-split-pane {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  margin-bottom: 5px;
}

.ms-flex-table {
  flex: 1 1 auto;
  min-height: 0;
}

@media (max-width: 1200px) {
  .my-sharing-layout {
    flex-direction: column;
    height: auto !important;
    overflow-y: auto !important;
    display: block;
  }

  .ms-left-col,
  .ms-right-col {
    width: 100%;
    height: auto !important;
    overflow: visible !important;
    display: block;
  }

  .ms-card,
  .ms-right-col {
    height: 600px !important;
    margin-bottom: 20px;
    display: flex !important;
  }

  .ms-split-pane {
    flex: 1;
    min-height: 250px;
  }
}
</style>
