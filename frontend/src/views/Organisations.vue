<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Organisation/Organisations.vue. -->
<template>
  <Card role="main" aria-label="Organisations" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-hospital" title="Organisations"
          subtitle="An organisation with an NHS ODS code" />
      </div>
    </template>
    <template #content>
      <OrganisationTable
        :organisations="organisations"
        :organisation-total="organisationTotal"
        :can-edit="canEdit"
        @filter-value="loadLazyFilteredData"
        @load-lazy-data="loadLazyFilteredData"
        @reload="reloadData"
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

const organisations = ref<JsonOrganisation[]>([])
const organisationTotal = ref(0)
const updatingData = ref(false)
const canEdit = isDataStewardAdmin()

async function loadLazyFilteredData(lazyParams: OrganisationLazyParams) {
  organisations.value = await organisationService.getFilteredOrganisations(lazyParams)
  organisationTotal.value = await organisationService.getFilteredOrganisationTotal(lazyParams.filters)
}

async function reloadData() {
  updatingData.value = true
  try {
    await loadLazyFilteredData({ page: 0, rows: 20 })
  } finally {
    updatingData.value = false
  }
}

onMounted(async () => {
  await reloadData()
})
</script>
