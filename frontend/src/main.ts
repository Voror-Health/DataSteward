import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import PrimeVue from 'primevue/config'
import Aura from '@primevue/themes/aura'
import { definePreset } from '@primevue/themes'
import ToastService from 'primevue/toastservice'
import ConfirmationService from 'primevue/confirmationservice'
import CasdoorService from '@/services/casdoor'
import { loadProfile } from '@/services/userManager'
import { api } from '@/services/apiClient'
import './style.css'

// Reproduces the original DataSharingManager Vue3 app's PrimeVue theme, which shipped
// two prebuilt CSS bundles — "aura-light-blue" (light mode, primary = blue) and
// "aura-dark-indigo" (dark mode, primary = indigo) — see
// Original/DataSharingManager-master/VUE/frontend-vue3/dist/themes/*/theme.css. PrimeVue 4's
// Aura preset defaults to an emerald primary in both modes, so override just the primary
// palette per color scheme to match those two bundles' `--primary-color` values exactly
// (light: #3b82f6 = blue.500, dark: #818cf8 = indigo.400).
const DataStewardPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '{blue.50}',
      100: '{blue.100}',
      200: '{blue.200}',
      300: '{blue.300}',
      400: '{blue.400}',
      500: '{blue.500}',
      600: '{blue.600}',
      700: '{blue.700}',
      800: '{blue.800}',
      900: '{blue.900}',
      950: '{blue.950}',
    },
    colorScheme: {
      dark: {
        primary: {
          color: '{indigo.400}',
          contrastColor: '{surface.900}',
          hoverColor: '{indigo.300}',
          activeColor: '{indigo.200}',
        },
      },
    },
  },
})

const app = createApp(App)

app.use(router)
app.use(PrimeVue, {
  theme: {
    preset: DataStewardPreset,
    options: {
      darkModeSelector: '.p-dark',
    },
  },
})
app.use(ToastService)
app.use(ConfirmationService)

// Authenticate with Casdoor, then mount. The request interceptor in apiClient.ts
// already attaches the bearer token; touching `api` here just ensures the module
// is initialised before the first view loads.
void api

CasdoorService.init((authenticated) => {
  if (authenticated) {
    // The role selector's profile decides what the first page may show, so load it first (it never throws).
    loadProfile().then(() => app.mount('#app'))
  }
})
