import { createRouter, createWebHistory } from 'vue-router'
import { getAppBasePath } from '@/services/routes'
import { canView } from '@/services/userManager'
import Home from '@/views/Home.vue'

// User Manager views: users, applications (with policies), delegations.
// Keep KNOWN_ROUTES in src/services/routes.ts in sync.
const routes = [
  {
    path: '/',
    redirect: '/home',
  },
  {
    path: '/home',
    name: 'Home',
    component: Home,
  },
  {
    path: '/regions',
    name: 'Regions',
    component: () => import('@/views/Regions.vue'),
  },
  {
    path: '/regions/:uuid',
    name: 'RegionDetail',
    component: () => import('@/views/RegionDetail.vue'),
  },
  {
    path: '/organisations',
    name: 'Organisations',
    component: () => import('@/views/Organisations.vue'),
  },
  {
    path: '/organisations/:uuid',
    name: 'OrganisationDetail',
    component: () => import('@/views/OrganisationDetail.vue'),
  },
  {
    path: '/services',
    name: 'Services',
    component: () => import('@/views/Services.vue'),
  },
  {
    path: '/dsas',
    name: 'Dsas',
    component: () => import('@/views/Dsas.vue'),
  },
  {
    path: '/dsa/:uuid',
    name: 'DataSharingDetails',
    component: () => import('@/views/DsaDetail.vue'),
  },
  {
    path: '/dpas',
    name: 'Dpas',
    component: () => import('@/views/Dpas.vue'),
  },
  {
    path: '/dpa/:uuid',
    name: 'DataProcessingDetails',
    component: () => import('@/views/DpaDetail.vue'),
  },
  {
    path: '/cohorts',
    name: 'Cohorts',
    component: () => import('@/views/Cohorts.vue'),
  },
  {
    path: '/cohort/:uuid',
    name: 'CohortDetails',
    component: () => import('@/views/CohortDetail.vue'),
  },
  {
    path: '/dataSets',
    name: 'DataSets',
    component: () => import('@/views/DataSets.vue'),
  },
  {
    path: '/dataSet/:uuid',
    name: 'DataSetDetails',
    component: () => import('@/views/DataSetDetail.vue'),
  },
  {
    path: '/projects',
    name: 'Projects',
    component: () => import('@/views/Projects.vue'),
  },
  {
    path: '/project/:uuid',
    name: 'ProjectDetails',
    component: () => import('@/views/ProjectDetail.vue'),
  },
  {
    path: '/audit',
    name: 'Audit',
    component: () => import('@/views/Audit.vue'),
  },
  {
    path: '/mySharingOverview',
    name: 'MySharing',
    component: () => import('@/views/MySharing.vue'),
  },
  {
    path: '/users',
    name: 'Users',
    component: () => import('@/views/Users.vue'),
  },
  {
    path: '/applications',
    name: 'Applications',
    component: () => import('@/views/Applications.vue'),
  },
  {
    path: '/delegations',
    name: 'Delegations',
    component: () => import('@/views/Delegations.vue'),
  },
  {
    path: '/unauthorised',
    name: 'Unauthorised',
    component: () => import('@/views/Unauthorised.vue'),
  },
  {
    path: '/callback',
    name: 'Callback',
    // The OIDC callback is fully handled by CasdoorService.init() in main.ts.
    component: () => import('@/views/Callback.vue'),
  },
]

// Derive the app base path from the deployment URL at runtime.
// Works under any Tomcat context path: /, /vhp-datasteward/, /datasteward/, etc.
// e.g. "https://host:8443/vhp-datasteward/dataSets" → "/vhp-datasteward/"
function getRouterBase(): string {
  const pathname = window.location.pathname
  const segments = pathname.split('/').filter(Boolean)
  const firstSegment = segments[0]
  return firstSegment ? `/${firstSegment}/` : '/'
}

const router = createRouter({
  history: createWebHistory(getRouterBase()),
  routes,
})

// As the original DSM's router guard: every page needs Viewer (or better) on the selected project. With no User
// Manager assignments the Casdoor-role fallback lets every signed-in user view (services/userManager.ts).
const OPEN_ROUTES = ['Unauthorised', 'Callback']
router.beforeEach((to) => {
  if (OPEN_ROUTES.includes(String(to.name)) || canView()) return true
  return { name: 'Unauthorised', query: { from: to.fullPath } }
})

export default router
