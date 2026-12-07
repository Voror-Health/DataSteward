<!--
  Ported from the original DataSharingManager Vue3 src/components/PageHeader.vue.
  Voror theme (2026-12-07): the icon sits on a duotone tile and the title is in Lato Light (theme/voror-theme.css).
-->
<template>
  <div class="vr-page-header page-header">
    <span v-if="icon" class="vr-icon-tile"><i :class="icon"></i></span>
    <div class="vr-titles">
      <h4>{{ title }}</h4>
      <p v-if="subtitle">{{ subtitle }}</p>
    </div>
    <ProgressSpinner v-show="searching" class="spinner" strokeWidth="5" />
  </div>
</template>

<script setup lang="ts">
import ProgressSpinner from 'primevue/progressspinner'

withDefaults(
  defineProps<{
    searching?: boolean
    title?: string
    subtitle?: string
    icon?: string
  }>(),
  {
    searching: false,
    title: '',
    subtitle: '',
    icon: '',
  },
)
</script>

<style scoped>
.page-header {
  flex: 1;
  padding: 1rem 1.25rem 0.25rem;
  margin: 0;
}
.spinner {
  width: 36px;
  height: 36px;
  margin: 0 0 0 auto;
}
</style>
