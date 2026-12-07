<!-- Dev-only theme preview: the app's chrome and common PrimeVue components with sample data. -->
<template>
  <div class="vr-shell">
    <Sidebar :items="items" title="Data Steward" :logo-src="logo" />
    <div class="vr-main" :style="{ marginLeft: '260px' }">
      <NavBar user-name="Sophie Example" :header-items="navItems">
        <Button text label="Project: North East ICS (Admin)" icon="fa-solid fa-folder-tree" />
      </NavBar>
      <div style="padding: 12px; display: grid; gap: 12px">
        <div class="vr-hero">
          <h2>Good afternoon</h2>
          <p>48 million patient records from 9 clinical systems, one FHIR model.</p>
        </div>
        <Card>
          <template #header>
            <PageHeader icon="fa-solid fa-hospital" title="Organisations" subtitle="Organisations taking part in data sharing" />
          </template>
          <template #content>
            <div style="display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 12px; align-items: center">
              <IconField>
                <InputIcon class="fa-solid fa-magnifying-glass" />
                <InputText v-model="search" placeholder="Search by name or ODS code" />
              </IconField>
              <Select v-model="type" :options="types" placeholder="Organisation type" style="width: 14rem" />
              <Checkbox v-model="active" binary input-id="act" /><label for="act">Active only</label>
              <span style="flex: 1"></span>
              <Button label="Add organisation" icon="fa-solid fa-plus" />
              <Button label="Export" icon="fa-solid fa-download" severity="secondary" outlined />
            </div>
            <DataTable :value="rows" v-model:selection="selected" selection-mode="single" paginator :rows="5" striped-rows>
              <Column field="name" header="Name" sortable />
              <Column field="ods" header="ODS code" sortable />
              <Column field="system" header="Clinical system" />
              <Column field="records" header="Patient records" sortable>
                <template #body="{ data }">{{ data.records.toLocaleString() }}</template>
              </Column>
              <Column header="DPA">
                <template #body="{ data }">
                  <Tag :severity="data.dpa ? 'success' : 'danger'" :value="data.dpa ? 'In place' : 'Missing'" />
                </template>
              </Column>
            </DataTable>
          </template>
        </Card>
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <Card>
            <template #title>Form controls</template>
            <template #content>
              <div class="dsm-editor-grid" style="grid-template-columns: 1fr 1fr">
                <div class="dsm-field"><label>Name <span class="req">*</span></label><InputText v-model="search" /></div>
                <div class="dsm-field"><label>Start date</label><DatePicker v-model="date" show-icon /></div>
                <div class="dsm-field span-full"><label>Notes</label><Textarea rows="2" /></div>
              </div>
              <div style="display: flex; gap: 8px; margin-top: 8px; align-items: center">
                <ToggleSwitch v-model="active" /> <span>Publishing</span>
                <span style="flex: 1"></span>
                <Button label="Cancel" text />
                <Button label="Save" icon="fa-solid fa-check" />
              </div>
            </template>
          </Card>
          <Card>
            <template #title>Status and messages</template>
            <template #content>
              <div style="display: grid; gap: 8px">
                <Message severity="success">Agreement saved</Message>
                <Message severity="warn">Data set has no cohort</Message>
                <Message severity="error">The DPA has expired</Message>
                <div style="display: flex; gap: 6px; flex-wrap: wrap">
                  <span class="vr-pill success"><i class="fa-solid fa-circle-check"></i>Live</span>
                  <span class="vr-pill warning"><i class="fa-solid fa-triangle-exclamation"></i>Behind</span>
                  <span class="vr-pill danger"><i class="fa-solid fa-circle-xmark"></i>Failed</span>
                  <span class="vr-pill info"><i class="fa-solid fa-circle-info"></i>FHIR R4</span>
                </div>
                <Tabs value="0">
                  <TabList><Tab value="0">Publishers</Tab><Tab value="1">Subscribers</Tab><Tab value="2">Documents</Tab></TabList>
                </Tabs>
              </div>
            </template>
          </Card>
        </div>
      </div>
    </div>
    <Toast />
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Card from 'primevue/card'
import Button from 'primevue/button'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import InputText from 'primevue/inputtext'
import IconField from 'primevue/iconfield'
import InputIcon from 'primevue/inputicon'
import Select from 'primevue/select'
import Checkbox from 'primevue/checkbox'
import Tag from 'primevue/tag'
import DatePicker from 'primevue/datepicker'
import Textarea from 'primevue/textarea'
import ToggleSwitch from 'primevue/toggleswitch'
import Message from 'primevue/message'
import Tabs from 'primevue/tabs'
import TabList from 'primevue/tablist'
import Tab from 'primevue/tab'
import Toast from 'primevue/toast'
import Sidebar, { type SidebarItem } from '@/components/Sidebar.vue'
import NavBar, { type NavBarItem } from '@/components/NavBar.vue'
import PageHeader from '@/components/PageHeader.vue'
import logo from '@/assets/dsm-sidebar-logo.png'

const search = ref('')
const type = ref(null)
const types = ['GP practice', 'Acute trust', 'Community', 'ICS']
const active = ref(true)
const date = ref(new Date())
const selected = ref()
const rows = [
  { name: 'Riverside Medical Practice', ods: 'A81001', system: 'EMIS Web', records: 14211, dpa: true },
  { name: 'North Tees Hospitals', ods: 'RVW', system: 'Cerner', records: 412876, dpa: true },
  { name: 'Harbour View Surgery', ods: 'A81023', system: 'SystmOne', records: 9120, dpa: false },
  { name: 'Hillside Community Services', ods: 'RX4', system: 'Medicus', records: 66512, dpa: true },
  { name: 'Parkway Health Centre', ods: 'A81044', system: 'Vision', records: 11834, dpa: true },
]
const items: SidebarItem[] = [
  ['Home', 'fa-solid fa-house', 'Home'],
  ['My sharing', 'fa-solid fa-handshake', 'MySharing'],
  ['Regions', 'fa-solid fa-globe-europe', 'Regions'],
  ['Organisations', 'fa-solid fa-hospital', 'Organisations'],
  ['Services', 'fa-solid fa-clinic-medical', 'Services'],
  ['Data processing agreements', 'fa-solid fa-file-import', 'Dpas'],
  ['Data sharing agreements', 'fa-solid fa-file-export', 'Dsas'],
  ['Data sets', 'fa-solid fa-layer-group', 'DataSets'],
  ['Cohorts', 'fa-solid fa-people-group', 'Cohorts'],
  ['Projects', 'fa-solid fa-folder-tree', 'Projects'],
].map(([label, icon, routeName]) => ({ label, icon, routeName, available: true, command: () => {} }))
items.push({ label: 'Reporting', icon: 'fa-solid fa-chart-line', available: false, command: () => {} })
const navItems: NavBarItem[] = [
  { name: 'Help', icon: 'fa-regular fa-circle-question', command: () => {} },
  { name: 'Logout', icon: 'fa-solid fa-right-from-bracket', command: () => {} },
]
</script>
