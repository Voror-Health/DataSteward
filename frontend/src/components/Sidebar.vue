<!--
  Ported from the original DataSharingManager Vue3
  src/components/Sidebar.vue. Behavioural differences from the original:
  - Role-gating (`AccessManager`/UM `CheckRoleAccess`) is dropped for now — UM isn't merged
    into DataSteward yet (P3/P6), so every item is always clickable. Items whose route isn't
    built yet show a toast instead of navigating (see `unavailable()`), replacing the
    original's `noAccess()` toast — same UX pattern, different reason.
-->
<template>
  <aside
    id="sidebar"
    :style="{ width: sidebarWidth + 'px' }"
    @mouseover="openMenu"
    @mouseleave="closeMenu"
  >
    <div class="header">
      <div class="logo">
        <img :src="logoSrc" alt="App Logo" />
      </div>
      <div class="title">
        <h2 :style="titleStyle">{{ title }}</h2>
        <ToggleButton
          v-model="pinned"
          aria-label="pin-sidebar"
          class="pinButton"
          role="checkbox"
          onLabel=""
          offLabel=""
          onIcon="fa-solid fa-thumbtack"
          offIcon="fa-solid fa-thumbtack"
        />
      </div>
    </div>
    <div class="content">
      <ul>
        <li
          v-for="item in items"
          :key="item.label"
          :data-cy="`sidebar-${item.label}`"
          role="button"
          @click="item.available ? item.command() : unavailable()"
        >
          <div style="width: 60px">
            <i :class="item.icon"></i>
          </div>
          <div style="width: 200px; margin: 0 0 0 6px">
            <p :style="textStyle">{{ item.label }}</p>
          </div>
        </li>
      </ul>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import ToggleButton from 'primevue/togglebutton'
import { useToast } from 'primevue/usetoast'

export interface SidebarItem {
  label: string
  icon: string
  routeName?: string
  available: boolean
  command: () => void
}

const props = withDefaults(
  defineProps<{
    title?: string
    textStyle?: string
    titleStyle?: string
    logoSrc?: string
    items: SidebarItem[]
  }>(),
  {
    title: 'Sidebar',
    textStyle: '',
    titleStyle: '',
    logoSrc: '',
  },
)

const emit = defineEmits<{ pinned: []; toggled: [] }>()

const toast = useToast()

const pinnedStored = localStorage.getItem('sidebarPinned') !== 'false'
const minWidth = ref(60)
const maxWidth = 260
const sidebarWidth = ref(pinnedStored ? maxWidth : 60)
const pinned = ref(pinnedStored)

function updateSize() {
  if (window.innerWidth <= 768) {
    minWidth.value = 0
    sidebarWidth.value = 0
  } else {
    minWidth.value = 60
    sidebarWidth.value = pinned.value ? maxWidth : 60
  }
}

function openMenu() {
  sidebarWidth.value = maxWidth
  emit('toggled')
}

function closeMenu() {
  if (!pinned.value) {
    sidebarWidth.value = window.innerWidth <= 768 ? 0 : minWidth.value
  }
}

function unavailable() {
  toast.add({
    severity: 'info',
    summary: 'Not yet available',
    detail: 'This screen has not been built in DataSteward yet.',
    life: 5000,
  })
}

watch(pinned, (val) => {
  localStorage.setItem('sidebarPinned', String(val))
  openMenu()
  emit('pinned')
})

function handleResize() {
  updateSize()
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  updateSize()
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
})

defineExpose({ openMenu })
</script>

<style scoped>
#sidebar {
  position: fixed;
  height: 103vh;
  overflow: hidden;
  background-color: var(--voror-primary);
  overflow-y: auto;
  white-space: nowrap;
  transition: all 0.15s ease;
  color: white;
  z-index: 1000;
}
.header {
  background-color: var(--voror-secondary);
  margin: 5px 0 0 0;
  padding: 0;
  height: 60px;
  display: flex;
  align-items: center;
  color: white;
}
.logo {
  width: 60px;
  min-width: 60px;
  margin: 0;
  padding: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}
.logo img {
  width: 3rem;
  color: white;
}
.title {
  font-size: 13px;
  display: flex;
  align-items: center;
  margin: 0;
  text-align: left;
  overflow: hidden;
}
.content {
  background-color: var(--voror-primary);
}
i {
  font-size: 2.5rem;
}
li {
  list-style-type: none;
  display: flex;
  padding: 1.166vh 0;
  margin: 0;
  cursor: pointer;
}
li:hover {
  background-color: var(--voror-primary-hover);
}
li i {
  margin: 0 20px;
  padding: 0;
  font-size: 1.2rem;
}
li p {
  padding: 0;
  margin: 3px 0 0 0;
  white-space: nowrap;
  text-align: left;
}
ul {
  padding: 0;
  margin: 0;
}
.pinButton {
  width: 32px;
  height: 32px;
  margin: 10px 0 0 16px;
  display: block;
}
.pinButton :deep(.p-togglebutton-label) {
  display: none;
}
.pinButton :deep(.p-button-icon) {
  color: white !important;
  font-size: 1rem;
}
.pinButton i {
  color: white !important;
}
@media (max-width: 768px) {
  .pinButton {
    display: none;
  }
}
</style>
