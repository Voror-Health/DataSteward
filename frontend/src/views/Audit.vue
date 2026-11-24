<!--
  Audit trail (admins). Replaces the original DSM Audit page (DataSharingManager/Components/Audit/Audit.vue), which
  read the same `audit` table through UI-AuditTrail. Rows written by DataSteward carry a title, the item and what
  changed; older rows written by the original DSM are shown as stored.
-->
<template>
  <Card role="main" aria-label="Audit" class="dsm-full-height-card">
    <template #header>
      <div style="display: flex; flex-shrink: 0">
        <PageHeader :searching="loading" icon="fa-solid fa-history" title="Audit" subtitle="Changes made in DataSteward" />
      </div>
    </template>
    <template #content>
      <div v-if="!isAdmin">Only DataSteward admins can see the audit trail.</div>
      <div v-else class="dsm-flex-table-container">
        <div class="audit-filters">
          <Dropdown v-model="itemType" :options="auditItemTypeOptions" option-value="num" option-label="name" show-clear placeholder="All item types" @change="reload" />
          <InputText v-model="user" placeholder="User" @keyup.enter="reload" />
          <InputText v-model="itemUuid" placeholder="Item uuid" @keyup.enter="reload" />
          <Button text icon="fa-solid fa-magnifying-glass" aria-label="Search" @click="reload" />
        </div>
        <DataTable
          lazy
          paginator
          scrollable
          scroll-height="flex"
          style="flex: 1 1 auto; min-height: 0"
          :rows="pageSize"
          :rows-per-page-options="[20, 50, 100]"
          :total-records="count"
          :first="(page - 1) * pageSize"
          :value="entries"
          :loading="loading"
          data-key="id"
          @page="onPage"
        >
          <Column field="timestamp" header="When" style="width: 14rem">
            <template #body="{ data }">{{ formatTimestamp(data.timestamp) }}</template>
          </Column>
          <Column field="userId" header="User" />
          <Column field="auditType" header="Action" style="width: 6rem">
            <template #body="{ data }">{{ actionName(data.auditType) }}</template>
          </Column>
          <Column field="itemType" header="Item type">
            <template #body="{ data }">{{ itemTypeName(data.itemType) }}</template>
          </Column>
          <Column field="title" header="Change">
            <template #body="{ data }">
              <Button class="clickableColumn" text @click="openDetail(data.id)">{{ data.title || 'View' }}</Button>
            </template>
          </Column>
        </DataTable>
      </div>
    </template>
  </Card>

  <Dialog v-model:visible="showDetail" modal :closable="true" :header="detail?.title || 'Audit entry'" class="dsm-fixed-dialog" style="width: min(900px, 95vw)">
    <div v-if="detail">
      <p>
        {{ formatTimestamp(detail.timestamp) }} &middot; {{ detail.userId }} &middot; {{ actionName(detail.auditType) }}
        {{ itemTypeName(detail.itemType) }}
      </p>
      <pre class="audit-json">{{ prettyJson(detail.auditJson) }}</pre>
    </div>
  </Dialog>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import Card from 'primevue/card'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Button from 'primevue/button'
import Dialog from 'primevue/dialog'
import Dropdown from 'primevue/dropdown'
import InputText from 'primevue/inputtext'
import { useToast } from 'primevue/usetoast'
import PageHeader from '@/components/PageHeader.vue'
import { isDataStewardAdmin } from '@/services/admin'
import { auditActionOptions, auditItemTypeOptions, getAudit, getAuditDetail, type AuditEntry } from '@/services/audit.service'

const toast = useToast()
const isAdmin = isDataStewardAdmin()
const entries = ref<AuditEntry[]>([])
const count = ref(0)
const page = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const itemType = ref<number | null>(null)
const user = ref('')
const itemUuid = ref('')
const showDetail = ref(false)
const detail = ref<AuditEntry | null>(null)

function actionName(id: number) {
  return auditActionOptions.find((o) => o.num === id)?.name ?? String(id)
}

function itemTypeName(id: number) {
  return auditItemTypeOptions.find((o) => o.num === id)?.name ?? String(id)
}

function formatTimestamp(ts?: string) {
  if (!ts) return ''
  const [date, time] = ts.split('T')
  const [y, m, d] = date.split('-')
  return `${d}/${m}/${y} ${(time ?? '').slice(0, 8)}`
}

function prettyJson(json?: string) {
  if (!json) return ''
  try {
    return JSON.stringify(JSON.parse(json), null, 2)
  } catch {
    return json
  }
}

async function load() {
  loading.value = true
  try {
    const res = await getAudit({
      page: page.value,
      pageSize: pageSize.value,
      itemType: itemType.value ?? undefined,
      user: user.value.trim() || undefined,
      itemUuid: itemUuid.value.trim() || undefined,
    })
    entries.value = res.entries
    count.value = res.count
  } catch (err) {
    console.error('Failed to load the audit trail', err)
    toast.add({ severity: 'error', summary: 'Could not load the audit trail', life: 5000 })
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

function onPage(e: { page: number; rows: number }) {
  page.value = e.page + 1
  pageSize.value = e.rows
  load()
}

async function openDetail(id: string) {
  try {
    detail.value = await getAuditDetail(id)
    showDetail.value = true
  } catch (err) {
    console.error('Failed to load audit entry', err)
    toast.add({ severity: 'error', summary: 'Could not load the audit entry', life: 5000 })
  }
}

onMounted(() => {
  if (isAdmin) load()
})
</script>

<style scoped>
.audit-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 0.5rem;
  flex: 0 0 auto;
}
.audit-json {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 0.85rem;
  max-height: 60vh;
  overflow: auto;
}
</style>
