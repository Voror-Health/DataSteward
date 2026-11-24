<!-- Port of the original DSM /unauthorised page: shown when the selected project grants no DataSteward access. -->
<template>
  <Card role="main" aria-label="Not authorised" class="dsm-full-height-card">
    <template #header>
      <PageHeader icon="fa-solid fa-lock" title="Not authorised" subtitle="Your selected project does not give you access to DataSteward" />
    </template>
    <template #content>
      <p v-if="state.selected">
        You are acting as <b>{{ state.selected.projectName ?? state.selected.projectId }}</b>
        ({{ state.selected.organisationName ?? state.selected.organisationId }}), which grants no DataSteward access profile.
      </p>
      <p v-if="others.length">Choose another project in the role selector at the top of the page, or one of these:</p>
      <ul>
        <li v-for="p in others" :key="p.id">
          <Button text :label="`${p.projectName ?? p.projectId} (${p.organisationName ?? p.organisationId}) - ${levelOf(p)}`" @click="choose(p)" />
        </li>
      </ul>
      <p v-if="!others.length">Ask a DataSteward administrator to give one of your projects an application policy with DataSteward access.</p>
    </template>
  </Card>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import Card from 'primevue/card'
import Button from 'primevue/button'
import PageHeader from '@/components/PageHeader.vue'
import { levelOf, selectProject, state, type UserProject } from '@/services/userManager'

const router = useRouter()
const others = computed(() => (state.profile?.projects ?? []).filter((p) => levelOf(p) !== 'None'))

function choose(p: UserProject) {
  selectProject(p)
  router.push(typeof router.currentRoute.value.query.from === 'string' ? router.currentRoute.value.query.from : '/home')
}
</script>
