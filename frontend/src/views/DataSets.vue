<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Dataset/DataSets.vue. -->
<template>
  <Card role="main" aria-label="Data sets" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-layer-group" title="Data sets"
          subtitle="A definition of what data is used in a project" />
      </div>
    </template>
    <template #content>
      <DataSetTable :data-sets="dataSets" :can-edit="isDataStewardAdmin()" @reload="load" />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { isDataStewardAdmin } from '@/services/admin'
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import DataSetTable from '@/components/dsm/DataSetTable.vue'
import * as dataSetService from '@/services/dataset.service'
import type { JsonDataSet } from '@/services/dataset.service'

const dataSets = ref<JsonDataSet[]>([])
const updatingData = ref(false)

async function load() {
  updatingData.value = true
  try {
    dataSets.value = await dataSetService.getAllDataSets()
  } finally {
    updatingData.value = false
  }
}

onMounted(load)
</script>
