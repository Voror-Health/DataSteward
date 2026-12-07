// Dev-only theme preview (theme-preview.html): no Casdoor, no API, sample data only.
import { createApp } from 'vue'
import { createRouter, createMemoryHistory } from 'vue-router'
import PrimeVue from 'primevue/config'
import Aura from '@primevue/themes/aura'
import { definePreset } from '@primevue/themes'
import ToastService from 'primevue/toastservice'
import { vororPreset } from '@/theme/voror-preset'
import { initThemeMode } from '@/theme/voror-theme-mode'
import Preview from './Preview.vue'
import '../style.css'

initThemeMode()

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: '/', redirect: '/organisations' },
    { path: '/organisations', name: 'Organisations', component: Preview },
  ],
})

createApp(Preview)
  .use(router)
  .use(PrimeVue, { theme: { preset: definePreset(Aura, vororPreset), options: { darkModeSelector: '.vr-dark' } } })
  .use(ToastService)
  .mount('#app')
router.push('/organisations')
