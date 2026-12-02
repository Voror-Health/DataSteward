<!--
  Ported from the original DataSharingManager Vue3 src/App.vue. Differences from the
  original:
  - Keycloak -> Casdoor (see services/casdoor.ts); the whole app already only mounts once
    Casdoor auth succeeds (main.ts), so there's no login-gate branch here like the original's
    `v-if="currentPage !== 'Login'"`.
  - The original's RoleSelector sits in the nav bar (services/userManager.ts has the access rules). Changing the
    selected project remounts the current page so its edit controls follow the new access level, or goes to
    /unauthorised if the new project grants no DataSteward access.
  - Sidebar items carry an `available` flag instead of role-gated `allowAccess`: entries for
    screens actually built route normally, the rest show a toast (see Sidebar.vue) until their
    phase lands. The full item list mirrors the original's real DSM+UM navigation exactly so
    the layout/menu is complete now, even though only Regions/Organisations work today.
-->
<template>
  <div>
    <Sidebar
      ref="sidebar"
      text-style="font-size: 14px"
      title-style="white-space: pre-line; font-size: 18px; margin-top:2px; min-width: 8rem; width: 8rem"
      tabindex="0"
      role="region"
      aria-label="sidebar"
      :items="sidebarItems"
      title="Data Steward"
      :logo-src="logo"
      @pinned="pinSidebar"
    />

    <NavBar :user-name="userName" :header-items="navbarItems" @toggle-sidebar="toggle">
      <RoleSelector @selected-project-changed="onSelectedProjectChanged" />
    </NavBar>

    <div
      class="router-wrapper"
      :style="{ margin: '10px 10px 0 ' + contentOffset + 'px' }"
      style="height: calc(100vh - 80px)"
    >
      <RouterView style="height: 100%; margin-bottom: 10px" :key="viewKey + ':' + ((route.params.uuid as string) ?? route.path)" />
    </div>
    <Toast position="bottom-right" />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { useRouter, useRoute, RouterView } from 'vue-router'
import Toast from 'primevue/toast'
import Sidebar, { type SidebarItem } from '@/components/Sidebar.vue'
import NavBar, { type NavBarItem } from '@/components/NavBar.vue'
import CasdoorService from '@/services/casdoor'
import { hasCasdoorAdminRole } from '@/services/admin'
import RoleSelector from '@/components/RoleSelector.vue'
import { canView } from '@/services/userManager'
import ThemeHelper from '@/services/themeHelper'
import logo from '@/assets/dsm-sidebar-logo.png'

const router = useRouter()
const route = useRoute()

const sidebar = ref<InstanceType<typeof Sidebar>>()
const userName = ref<string | null>(null)
const viewKey = ref(0)

function onSelectedProjectChanged() {
  viewKey.value++
  if (!canView()) {
    router.push({ name: 'Unauthorised', query: { from: route.fullPath } })
  } else if (route.name === 'Unauthorised') {
    router.push(typeof route.query.from === 'string' ? route.query.from : '/home')
  }
}

const pinnedStored = localStorage.getItem('sidebarPinned') !== 'false'
const contentOffset = ref(pinnedStored ? 270 : 70)

const navbarItems: NavBarItem[] = [
  {
    name: 'Help',
    icon: 'fa-regular fa-circle-question',
    command: () => window.open('https://wiki.voror.co.uk/index.php?title=Data_Sharing_Manager', '_blank'),
  },
  {
    name: 'Logout',
    icon: 'fa-solid fa-right-from-bracket',
    command: () => CasdoorService.LogOut(),
  },
]

// Mirrors the original App.vue's real DSM+UM sidebarItems list. `available: true` only for
// routes actually built so far (Regions, Organisations) — see the class comment above.
const sidebarItems: SidebarItem[] = reactive([
  {
    label: 'Home',
    icon: 'fa-solid fa-house',
    routeName: 'Home',
    available: true,
    command: () => router.push('/home'),
  },
  {
    label: 'My sharing',
    icon: 'fa-solid fa-handshake',
    routeName: 'MySharing',
    available: true,
    command: () => router.push('/mySharingOverview'),
  },
  {
    label: 'Regions',
    icon: 'fa-solid fa-globe-europe',
    routeName: 'Regions',
    available: true,
    command: () => router.push('/regions'),
  },
  {
    label: 'Organisations',
    icon: 'fa-solid fa-hospital',
    routeName: 'Organisations',
    available: true,
    command: () => router.push('/organisations'),
  },
  {
    label: 'Services',
    icon: 'fa-solid fa-clinic-medical',
    routeName: 'Services',
    available: true,
    command: () => router.push('/services'),
  },
  {
    label: 'Data processing agreements',
    icon: 'fa-solid fa-file-import',
    routeName: 'Dpas',
    available: true,
    command: () => router.push('/dpas'),
  },
  {
    label: 'Data sharing agreements',
    icon: 'fa-solid fa-file-export',
    routeName: 'Dsas',
    available: true,
    command: () => router.push('/dsas'),
  },
  {
    label: 'Data sets',
    icon: 'fa-solid fa-layer-group',
    routeName: 'DataSets',
    available: true,
    command: () => router.push('/dataSets'),
  },
  {
    label: 'Cohorts',
    icon: 'fa-solid fa-people-group',
    routeName: 'Cohorts',
    available: true,
    command: () => router.push('/cohorts'),
  },
  {
    label: 'Projects',
    icon: 'fa-solid fa-folder-tree',
    routeName: 'Projects',
    available: true,
    command: () => router.push('/projects'),
  },
  { label: 'Reporting', icon: 'fa-solid fa-chart-line', available: false, command: () => {} },
  { label: 'Subscriber dashboard', icon: 'fa-solid fa-stream', available: false, command: () => {} },
  // Admin-only, as the audit API.
  ...(hasCasdoorAdminRole()
    ? [{ label: 'Audit', icon: 'fa-solid fa-history', routeName: 'Audit', available: true, command: () => router.push('/audit') }]
    : []),
  // User Manager screens, for Casdoor admins (the user API is admin-only; applications and delegations are open to
  // read but only admins change them).
  ...(hasCasdoorAdminRole()
    ? [
        { label: 'Users', icon: 'fa-solid fa-users', routeName: 'Users', available: true, command: () => router.push('/users') },
        { label: 'Applications', icon: 'fa-solid fa-cubes', routeName: 'Applications', available: true, command: () => router.push('/applications') },
        { label: 'Delegations', icon: 'fa-solid fa-share-nodes', routeName: 'Delegations', available: true, command: () => router.push('/delegations') },
      ]
    : []),
])

function toggle() {
  sidebar.value?.openMenu()
}

function pinSidebar() {
  const pinned = localStorage.getItem('sidebarPinned') !== 'false'
  contentOffset.value = pinned ? 270 : 70
}

function updateContentOffset() {
  if (window.innerWidth <= 768) {
    contentOffset.value = 0
  } else {
    const pinned = localStorage.getItem('sidebarPinned') !== 'false'
    contentOffset.value = pinned ? 270 : 70
  }
}

function handleResize() {
  updateContentOffset()
}

onMounted(() => {
  ThemeHelper.init()
  window.addEventListener('resize', handleResize)
  updateContentOffset()
  userName.value = CasdoorService.GetUserName()
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
})
</script>

<style>
html {
  background-color: var(--p-surface-100);
}
</style>
