<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Region/RegionsView.vue. -->
<template>
  <Card role="main" aria-label="Regions" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-globe-europe" title="Regions"
          subtitle="A grouping construct for a set of organisations or other regions" />
      </div>
    </template>
    <template #content>
      <RegionTable :regions="regions" :can-edit="isDataStewardAdmin()" @reload="loadRegions" />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { isDataStewardAdmin } from '@/services/admin'
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import RegionTable from '@/components/dsm/RegionTable.vue'
import * as regionService from '@/services/region.service'
import type { JsonRegion } from '@/services/region.service'

const regions = ref<JsonRegion[]>([])
const updatingData = ref(false)

async function loadRegions() {
  updatingData.value = true
  try {
    regions.value = await regionService.getAllRegions()
  } finally {
    updatingData.value = false
  }
}

onMounted(() => loadRegions())
</script>
