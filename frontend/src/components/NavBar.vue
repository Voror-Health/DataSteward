<!-- Ported from the original DataSharingManager Vue3 src/components/NavBar.vue. -->
<template>
  <div class="header" style="background-color: var(--p-surface-0); padding-right: 8px">
    <Button text aria-label="toggle sidebar" class="toggle-sidebar" @click="$emit('toggleSidebar')">
      &#9776;
    </Button>
    <div class="header-right">
      <slot />
      <div class="profile-wrapper" @click.outside="showTheme = false">
        <Button ref="profileBtn" text aria-label="profile" @click="showTheme = !showTheme">
          <i style="padding: 8px 8px 6px 0; font-size: 18px" class="fa-solid fa-user"></i>
          <div v-if="userName">Hi {{ userName }}</div>
        </Button>
        <div v-if="showTheme" class="theme-dropdown">
          <SelectButton v-model="viewMode" :options="viewModeOptions" />
        </div>
      </div>
      <Button v-for="item in headerItems" :id="item.name" :key="item.name" text @click="item.command">
        <i style="padding: 8px 0 6px 0; font-size: 18px" :class="item.icon"></i>
      </Button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onMounted } from 'vue'
import Button from 'primevue/button'
import SelectButton from 'primevue/selectbutton'
import ThemeHelper, { type ThemeMode } from '@/services/themeHelper'

export interface NavBarItem {
  name: string
  icon: string
  command: () => void
}

withDefaults(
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
const viewMode = ref<ThemeMode>('Light')
const viewModeOptions: ThemeMode[] = ['Light', 'Dark']

watch(viewMode, (mode) => {
  ThemeHelper.switchTheme(mode)
  showTheme.value = false
})

onMounted(() => {
  const stored = localStorage.getItem(ThemeHelper.STORAGE_KEY) as ThemeMode | null
  if (stored) viewMode.value = stored
})
</script>

<style scoped>
.header {
  width: 101%;
  min-width: 100%;
  margin: -64px 0 0 -8px;
  overflow: hidden;
  color: #04466b;
  outline: lightgray double 1px;
}
.header-right {
  float: right;
}
.toggle-sidebar {
  float: left;
  display: none;
}
.profile-wrapper {
  position: relative;
  display: inline-block;
}
.theme-dropdown {
  position: absolute;
  top: 100%;
  right: 0;
  background-color: var(--p-surface-0);
  border: 1px solid var(--p-surface-200);
  border-radius: 6px;
  padding: 8px;
  z-index: 1000;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
}
@media (max-width: 768px) {
  .toggle-sidebar {
    font-size: 1.4rem;
    display: block;
  }
}
</style>
