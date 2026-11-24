// Light/dark toggle, ported from the original DataSharingManager Vue3
// DataSharingManager/helpers/ThemeHelper.ts. The original swaps a <link id="theme-link">
// between two PrimeVue 3 prebuilt CSS bundles (aura-light-blue / aura-dark-indigo). This app
// uses PrimeVue 4's design-token preset (see main.ts's DataStewardPreset, which already bakes
// in both the light-blue and dark-indigo primary palettes), so there is no stylesheet to swap —
// toggling the `.p-dark` class (main.ts's configured darkModeSelector) is enough for both the
// PrimeVue component theme and the --voror-* app-chrome vars below (style.css scopes the dark
// overrides under the same class).

const STORAGE_KEY = 'dsm-user-theme'
const DARK_CLASS = 'p-dark'

export type ThemeMode = 'Light' | 'Dark'

function applyCustomClass(mode: ThemeMode): void {
  document.documentElement.classList.toggle(DARK_CLASS, mode === 'Dark')
}

function init(): ThemeMode {
  const stored = localStorage.getItem(STORAGE_KEY) as ThemeMode | null
  const systemPrefersDark = window.matchMedia?.('(prefers-color-scheme: dark)').matches

  const mode: ThemeMode = stored ?? (systemPrefersDark ? 'Dark' : 'Light')
  applyCustomClass(mode)
  return mode
}

function switchTheme(mode: ThemeMode): void {
  applyCustomClass(mode)
  localStorage.setItem(STORAGE_KEY, mode)
}

const ThemeHelper = {
  STORAGE_KEY,
  init,
  switchTheme,
}

export default ThemeHelper
