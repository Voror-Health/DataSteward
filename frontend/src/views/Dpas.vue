<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/DPA/DataProcessingAgreements.vue. -->
<template>
  <Card role="main" aria-label="Data processing agreements" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-file-import" title="Data processing agreements"
          subtitle="An agreement between the publishers and the data service" />
      </div>
    </template>
    <template #content>
      <DpaTable :dpas="dpas" :can-edit="isDataStewardAdmin()" @reload="loadDpas" />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { isDataStewardAdmin } from '@/services/admin'
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import DpaTable from '@/components/dsm/DpaTable.vue'
import * as dpaService from '@/services/dpa.service'
import type { JsonDPA } from '@/services/dpa.service'

const dpas = ref<JsonDPA[]>([])
const updatingData = ref(false)

async function loadDpas() {
  updatingData.value = true
  try {
    dpas.value = await dpaService.getAllDpas()
  } finally {
    updatingData.value = false
  }
}

onMounted(() => loadDpas())
</script>
