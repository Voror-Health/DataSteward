<!--
  Ported from the original DataSharingManager Vue3
  DataSharingManager/Components/Additionals/AddressTable.vue. Read-only for now — see
  RegionTable.vue's header comment (writes need the P4 audit-compare writer).
-->
<template>
  <div style="display: flex; flex-direction: column">
    <DataTable paginator :rows="5" :rows-per-page-options="[5, 10, 20, 50]" :value="data" data-key="uuid">
      <Column field="buildingName" sortable header="Name" style="width: 30%" />
      <Column field="numberAndStreet" sortable header="Number and street" style="width: 20%" />
      <Column field="locality" sortable header="Locality" style="width: 15%" />
      <Column field="city" sortable header="City" style="width: 15%" />
      <Column field="county" sortable header="County" style="width: 10%" />
      <Column field="postcode" sortable header="Postcode" style="width: 10%" />
    </DataTable>
  </div>
</template>

<script setup lang="ts">
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import type { JsonAddress } from '@/services/organisation.service'

defineProps<{
  data: JsonAddress[]
}>()
</script>
