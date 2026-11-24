<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Service/Services.vue.
     Reuses OrganisationTable exactly like the original (a "service" is just an organisation
     row with is_service=1 — same table, same OrganisationDetail page, different search filter). -->
<template>
  <Card role="main" aria-label="Services" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-clinic-medical" title="Services"
          subtitle="A named service providing care, linked to an organisation" />
      </div>
    </template>
    <template #content>
      <OrganisationTable
        :organisations="services"
        :organisation-total="serviceTotal"
        :can-edit="canEdit"
        @filter-value="loadLazyFilteredData"
        @load-lazy-data="loadLazyFilteredData"
        @reload="loadLazyFilteredData({ page: 0, rows: 20 })"
      />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import OrganisationTable from '@/components/dsm/OrganisationTable.vue'
import { isDataStewardAdmin } from '@/services/admin'
import * as organisationService from '@/services/organisation.service'
import type { JsonOrganisation, OrganisationLazyParams } from '@/services/organisation.service'

const services = ref<JsonOrganisation[]>([])
const serviceTotal = ref(0)
const updatingData = ref(false)
const canEdit = isDataStewardAdmin()

async function loadLazyFilteredData(lazyParams: OrganisationLazyParams) {
  services.value = await organisationService.getFilteredOrganisations(lazyParams, 'services')
  serviceTotal.value = await organisationService.getFilteredOrganisationTotal(lazyParams.filters, 'services')
}

onMounted(async () => {
  updatingData.value = true
  try {
    await loadLazyFilteredData({ page: 0, rows: 20 })
  } finally {
    updatingData.value = false
  }
})
</script>
