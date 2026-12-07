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

import { vororPreset } from '@/theme/voror-preset'
import { initThemeMode } from '@/theme/voror-theme-mode'

// Voror theme (canonical copy: D:\VHP\voror\themes\ui): Aura with the Voror navy palette and blue-tinted / blue-black surfaces.
// Dark mode is the shared `vr-dark` class on <html>; set it before mounting so the first paint is right.
// 'dsm-user-theme' is the key the earlier Light/Dark switch used.
const DataStewardPreset = definePreset(Aura, vororPreset)
initThemeMode({ legacyKeys: ['dsm-user-theme'] })

const app = createApp(App)

app.use(router)
app.use(PrimeVue, {
  theme: {
    preset: DataStewardPreset,
    options: {
      darkModeSelector: '.vr-dark',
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
