<!--
  Ported from the original DataSharingManager Vue3
  src/components/Sidebar.vue. Behavioural differences from the original:
  - Role-gating (`AccessManager`/UM `CheckRoleAccess`) is dropped for now — UM isn't merged
    into DataSteward yet (P3/P6), so every item is always clickable. Items whose route isn't
    built yet show a toast instead of navigating (see `unavailable()`), replacing the
    original's `noAccess()` toast — same UX pattern, different reason.
  - Voror theme (2026-12-07): navy sidebar with the network motif, active item highlighted (detail pages light
    up their list's entry), styles from theme/voror-theme.css. Same hover-to-open and pin behaviour.
-->
<template>
  <aside
    id="sidebar"
    class="vr-sidebar"
    :class="{ collapsed: sidebarWidth < maxWidth }"
    :style="{ width: sidebarWidth + 'px' }"
    @mouseover="openMenu"
    @mouseleave="closeMenu"
  >
    <div class="vr-sidebar-brand">
      <img v-if="logoSrc" :src="logoSrc" alt="" />
      <div class="vr-brand-text">
        <span class="vr-brand-name">{{ title }}</span>
        <span class="vr-brand-org">Voror Health</span>
      </div>
      <button
        type="button"
        class="pin-button"
        :class="{ pinned }"
        role="checkbox"
        :aria-checked="pinned"
        aria-label="pin-sidebar"
        :title="pinned ? 'Unpin the menu' : 'Keep the menu open'"
        @click="pinned = !pinned"
      >
        <i class="fa-solid fa-thumbtack"></i>
      </button>
    </div>
    <ul class="vr-nav">
      <li
        v-for="item in items"
        :key="item.label"
        class="vr-nav-item"
        :class="{ active: isActive(item), unavailable: !item.available }"
        :data-cy="`sidebar-${item.label}`"
        :title="sidebarWidth < maxWidth ? item.label : undefined"
        role="button"
        tabindex="0"
        @click="item.available ? item.command() : unavailable()"
        @keydown.enter="item.available ? item.command() : unavailable()"
      >
        <i :class="item.icon"></i>
        <span :style="textStyle">{{ item.label }}</span>
      </li>
    </ul>
    <div class="vr-sidebar-footer">
      <i class="fa-solid fa-code-branch"></i>Voror Health Platform · open source
    </div>
  </aside>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute } from 'vue-router'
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
const route = useRoute()

// detail pages light up the list they belong to
const parentRoute: Record<string, string> = {
  RegionDetail: 'Regions',
  OrganisationDetail: 'Organisations',
  DataSharingDetails: 'Dsas',
  DataProcessingDetails: 'Dpas',
  CohortDetails: 'Cohorts',
  DataSetDetails: 'DataSets',
  ProjectDetails: 'Projects',
}

function isActive(item: SidebarItem): boolean {
  if (!item.routeName) return false
  const name = String(route.name ?? '')
  return name === item.routeName || parentRoute[name] === item.routeName
}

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

void props
defineExpose({ openMenu })
</script>

<style scoped>
#sidebar {
  position: fixed;
  top: 0;
  left: 0;
  height: 100vh;
  overflow-x: hidden;
  overflow-y: auto;
  white-space: nowrap;
  transition: width 0.15s ease;
  z-index: 1000;
}
/* collapsed to icons: centre the icons and drop the text */
.collapsed .vr-sidebar-brand {
  padding: 0 0 0 13px;
}
.collapsed .vr-nav-item {
  margin: 1px 6px;
  padding: 0 0 0 11px;
}
.collapsed .vr-brand-text,
.collapsed .pin-button,
.collapsed .vr-nav-item span,
.collapsed .vr-sidebar-footer {
  visibility: hidden;
}
.pin-button {
  margin-left: auto;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: rgba(255, 255, 255, 0.55);
  cursor: pointer;
  transition: transform 0.15s ease, color 0.15s ease, background-color 0.15s ease;
  transform: rotate(45deg);
}
.pin-button:hover {
  background: var(--vr-sidebar-hover);
  color: #fff;
}
.pin-button.pinned {
  color: var(--vr-sidebar-indicator);
  transform: none;
}
@media (max-width: 768px) {
  .pin-button {
    display: none;
  }
}
</style>
