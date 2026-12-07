<!--
  Ported from the original DataSharingManager Vue3 src/components/NavBar.vue.
  Voror theme (2026-12-07): sticky top bar (theme/voror-theme.css), a light/dark quick toggle, and the profile menu
  offers Light / Dark / System (theme/voror-theme-mode.ts; the choice is shared with the other VHP apps on this host).
-->
<template>
  <header class="vr-topbar">
    <button type="button" class="vr-icon-btn toggle-sidebar" aria-label="toggle sidebar" @click="$emit('toggleSidebar')">
      <i class="fa-solid fa-bars"></i>
    </button>
    <span class="vr-spacer"></span>
    <slot />
    <button
      type="button"
      class="vr-icon-btn"
      :aria-label="dark ? 'Switch to light theme' : 'Switch to dark theme'"
      :title="dark ? 'Light theme' : 'Dark theme'"
      @click="toggleDark"
    >
      <i :class="dark ? 'fa-solid fa-sun' : 'fa-solid fa-moon'"></i>
    </button>
    <div ref="profileWrapper" class="profile-wrapper">
      <button type="button" class="vr-icon-btn vr-user" aria-label="profile" @click="showTheme = !showTheme">
        <span class="vr-avatar">{{ initials }}</span>
        <span v-if="userName" class="vr-user-name">{{ userName }}</span>
        <i class="fa-solid fa-chevron-down caret"></i>
      </button>
      <div v-if="showTheme" class="vr-popover">
        <span class="vr-popover-label">Theme</span>
        <div class="vr-theme-switch" role="group" aria-label="Theme">
          <button
            v-for="o in THEME_OPTIONS"
            :key="o.mode"
            type="button"
            :aria-pressed="mode === o.mode"
            @click="choose(o.mode)"
          >
            <i :class="o.icon"></i>{{ o.label }}
          </button>
        </div>
      </div>
    </div>
    <button
      v-for="item in headerItems"
      :id="item.name"
      :key="item.name"
      type="button"
      class="vr-icon-btn"
      :title="item.name"
      :aria-label="item.name"
      @click="item.command"
    >
      <i :class="item.icon"></i>
    </button>
  </header>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import {
  THEME_OPTIONS,
  getThemeMode,
  isDark,
  onThemeChange,
  setThemeMode,
  toggleDark,
  type ThemeMode,
} from '@/theme/voror-theme-mode'

export interface NavBarItem {
  name: string
  icon: string
  command: () => void
}

const props = withDefaults(
  defineProps<{
    headerItems?: NavBarItem[]
    userName?: string | null
  }>(),
  {
    headerItems: () => [],
    userName: null,
  },
)

defineEmits<{ toggleSidebar: [] }>()

const showTheme = ref(false)
const profileWrapper = ref<HTMLElement>()
const mode = ref<ThemeMode>(getThemeMode())
const dark = ref(isDark())

const initials = computed(() => {
  const n = (props.userName ?? '').trim()
  if (!n) return '?'
  const parts = n.split(/[\s._-]+/).filter(Boolean)
  return ((parts[0]?.[0] ?? '') + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase()
})

function choose(m: ThemeMode) {
  setThemeMode(m)
  showTheme.value = false
}

const stopListening = onThemeChange((d, m) => {
  dark.value = d
  mode.value = m
})

function onDocumentClick(e: MouseEvent) {
  if (showTheme.value && profileWrapper.value && !profileWrapper.value.contains(e.target as Node)) {
    showTheme.value = false
  }
}

onMounted(() => document.addEventListener('click', onDocumentClick))
onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  stopListening()
})
</script>

<style scoped>
.profile-wrapper {
  position: relative;
  display: inline-block;
}
.caret {
  font-size: 0.7rem !important;
  opacity: 0.6;
}
.toggle-sidebar {
  display: none;
}
@media (max-width: 768px) {
  .toggle-sidebar {
    display: inline-flex;
  }
}
</style>
