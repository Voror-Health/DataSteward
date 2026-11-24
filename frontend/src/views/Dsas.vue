<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/DSA/DataSharingAgreements.vue. -->
<template>
  <Card role="main" aria-label="Data sharing agreements" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-file-export" title="Data sharing agreements"
          subtitle="An overarching agreement between a set of publishers and subscribers" />
      </div>
    </template>
    <template #content>
      <DsaTable :dsas="dsas" :can-edit="isDataStewardAdmin()" @reload="load" />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { isDataStewardAdmin } from '@/services/admin'
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import DsaTable from '@/components/dsm/DsaTable.vue'
import * as dsaService from '@/services/dsa.service'
import type { JsonDSA } from '@/services/dsa.service'

const dsas = ref<JsonDSA[]>([])
const updatingData = ref(false)

async function load() {
  updatingData.value = true
  try {
    // Original de-dupes by uuid here to work around a legacy data quirk (duplicate rows with
    // the same id); kept for fidelity even though our raw-SQL DAL may not reproduce it.
    const all = await dsaService.getAllDsas()
    const map = new Map(all.map((d) => [d.uuid, d]))
    dsas.value = Array.from(map.values())
  } finally {
    updatingData.value = false
  }
}

onMounted(load)
</script>
