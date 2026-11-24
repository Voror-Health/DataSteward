<!--
  Ported from the original DataSharingManager Vue3 src/components/RoleSelector.vue: the project (organisation +
  project assignment) the user is acting as, shown in the nav bar. Click a project to act as it, click the star to
  make it the default. Hidden when the user has no User Manager assignments (the Casdoor-role fallback applies).
-->
<template>
  <Button v-if="state.selected" text aria-label="Role selector" class="role-selector" @click="toggle">
    <i class="fa-solid fa-briefcase" style="padding: 8px" />
    <span class="role-label">{{ label(state.selected) }}</span>
    <small class="role-level">{{ accessLevel() }}</small>
  </Button>
  <Popover ref="panel">
    <div class="role-list">
      <div v-for="project in state.profile?.projects ?? []" :key="project.id" class="role-row">
        <Button
          text
          :aria-label="project.default ? 'Default project' : 'Make this my default project'"
          :title="project.default ? 'Default project' : 'Make this my default project'"
          @click="star(project)"
        >
          <i :class="project.default ? 'fa-solid fa-star' : 'fa-regular fa-star'" />
        </Button>
        <Button text class="role-choice" :class="{ selected: project.id === state.selected?.id }" @click="choose(project)">
          <span>{{ label(project) }}</span>
          <small>{{ levelOf(project) === 'None' ? 'no DataSteward access' : levelOf(project) }}</small>
        </Button>
      </div>
    </div>
  </Popover>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Button from 'primevue/button'
import Popover from 'primevue/popover'
import { useToast } from 'primevue/usetoast'
import { accessLevel, levelOf, selectProject, setDefaultProject, state, type UserProject } from '@/services/userManager'

const emit = defineEmits<{ selectedProjectChanged: [] }>()
const toast = useToast()
const panel = ref<InstanceType<typeof Popover> | null>(null)

function label(p: UserProject) {
  return `${p.projectName ?? p.projectId} (${p.organisationName ?? p.organisationId})`
}

function toggle(event: Event) {
  panel.value?.toggle(event)
}

function choose(project: UserProject) {
  panel.value?.hide()
  if (project.id === state.selected?.id) return
  selectProject(project)
  emit('selectedProjectChanged')
}

async function star(project: UserProject) {
  try {
    await setDefaultProject(project)
  } catch (err) {
    console.error('Failed to set the default project', err)
    toast.add({ severity: 'error', summary: 'Default not saved', life: 4000 })
  }
}
</script>

<style scoped>
.role-selector {
  display: flex;
  align-items: center;
  gap: 4px;
  max-width: 40vw;
}
.role-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.role-level {
  opacity: 0.75;
  white-space: nowrap;
}
.role-list {
  display: flex;
  flex-direction: column;
  min-width: 18rem;
}
.role-row {
  display: flex;
  align-items: center;
}
.role-choice {
  flex: 1;
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  text-align: left;
}
.role-choice.selected {
  font-weight: bold;
}
</style>
