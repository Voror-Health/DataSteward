<!--
  Ported from the original DataSharingManager Vue3 Components/MySharing/MySharing.vue: the processing agreements,
  sharing agreements and projects of the organisation of the project selected in the role selector (the original
  called organisation/*FromList with that one organisation; here the existing per-organisation endpoints).
-->
<template>
  <Card role="main" aria-label="My sharing" class="dsm-full-height-card">
    <template #header>
      <PageHeader :searching="loading" icon="fa-solid fa-handshake" title="My sharing" :subtitle="subtitle" />
    </template>
    <template #content>
      <p v-if="!organisationId">
        You have no organisation to show: My sharing follows the project you act as in the role selector, and you have
        no project assignments yet. Ask a DataSteward administrator to assign you to a project on the Users page.
      </p>
      <div v-else class="my-sharing">
        <section>
          <h3>Processing agreements (publishing)</h3>
          <DpaTable :dpas="publishingDpas" subset />
        </section>
        <section>
          <h3>Sharing agreements (publishing)</h3>
          <DsaTable :dsas="publishingDsas" subset />
        </section>
        <section>
          <h3>Sharing agreements (subscribing)</h3>
          <DsaTable :dsas="subscribingDsas" subset />
        </section>
        <section>
          <h3>Projects (publishing)</h3>
          <ProjectTable :projects="publishingProjects" subset />
        </section>
      </div>
    </template>
  </Card>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import Card from 'primevue/card'
import { useToast } from 'primevue/usetoast'
import PageHeader from '@/components/PageHeader.vue'
import DpaTable from '@/components/dsm/DpaTable.vue'
import DsaTable from '@/components/dsm/DsaTable.vue'
import ProjectTable from '@/components/dsm/ProjectTable.vue'
import * as orgService from '@/services/organisation.service'
import { state } from '@/services/userManager'
import type { JsonDPA } from '@/services/dpa.service'
import type { JsonDSA } from '@/services/dsa.service'
import type { JsonProject } from '@/services/project.service'

const toast = useToast()
const loading = ref(false)
const publishingDpas = ref<JsonDPA[]>([])
const publishingDsas = ref<JsonDSA[]>([])
const subscribingDsas = ref<JsonDSA[]>([])
const publishingProjects = ref<JsonProject[]>([])

const organisationId = computed(() => state.selected?.organisationId ?? null)
const subtitle = computed(() =>
  state.selected ? `Agreements and projects of ${state.selected.organisationName ?? state.selected.organisationId}` : 'Your organisation\'s sharing',
)

onMounted(async () => {
  const org = organisationId.value
  if (!org) return
  loading.value = true
  try {
    const [dpas, pubDsas, subDsas, projects] = await Promise.all([
      orgService.getDpasPublishing(org),
      orgService.getDsasPublishing(org),
      orgService.getDsasSubscribing(org),
      orgService.getProjectsPublishing(org),
    ])
    publishingDpas.value = dpas
    publishingDsas.value = pubDsas
    subscribingDsas.value = subDsas
    publishingProjects.value = projects
  } catch (err) {
    console.error('Failed to load My sharing', err)
    toast.add({ severity: 'error', summary: 'Could not load your sharing', life: 5000 })
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.my-sharing {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1rem;
  overflow-y: auto;
  height: 100%;
}
.my-sharing h3 {
  margin: 0 0 0.5rem;
  font-size: 1rem;
}
@media (max-width: 1200px) {
  .my-sharing {
    grid-template-columns: 1fr;
  }
}
</style>
