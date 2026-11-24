<!-- Ported from the original DataSharingManager Vue3 DataSharingManager/Components/Cohort/Cohorts.vue. -->
<template>
  <Card role="main" aria-label="Cohorts" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="updatingData" icon="fa-solid fa-people-group" title="Cohorts"
          subtitle="A criteria for the selection of patients relating to a project" />
      </div>
    </template>
    <template #content>
      <CohortTable :cohorts="cohorts" :can-edit="isDataStewardAdmin()" @reload="load" />
    </template>
  </Card>
</template>

<script setup lang="ts">
import { isDataStewardAdmin } from '@/services/admin'
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import PageHeader from '@/components/PageHeader.vue'
import CohortTable from '@/components/dsm/CohortTable.vue'
import * as cohortService from '@/services/cohort.service'
import type { JsonCohort } from '@/services/cohort.service'

const cohorts = ref<JsonCohort[]>([])
const updatingData = ref(false)

async function load() {
  updatingData.value = true
  try {
    cohorts.value = await cohortService.getAllCohorts()
  } finally {
    updatingData.value = false
  }
}

onMounted(load)
</script>
