<!--
  Delegations (User Manager). Port of the legacy User Manager Delegation page: which organisations have delegated
  permission to administer users. A delegation is a tree of organisations under a root; each organisation below the
  root carries "create users" / "create super users" flags. The Users page uses delegations to offer an admin the users
  of their own organisation and of the organisations delegated to it.
  As legacy: super users (and everyone while User Manager is not set up) see every delegation; others see the
  delegations their selected organisation is in. Edit controls need edit rights; the API checks the Casdoor admin roles.
-->
<template>
  <Card role="main" aria-label="Delegations" class="dsm-full-height-card">
    <template #header>
      <PageHeader :searching="loading" icon="fa-solid fa-share-nodes" title="Delegations"
        subtitle="Which organisations have delegated permissions to administer users" />
    </template>
    <template #content>
      <div class="toolbar">
        <Select v-model="selectedUuid" :options="delegations" option-value="uuid" option-label="name" placeholder="Choose a delegation"
          style="min-width: 18rem" :empty-message="'No delegations'" @change="loadTree">
          <template #option="{ option }">{{ option.name }} <small>({{ option.rootOrganisationName ?? option.rootOrganisation }})</small></template>
        </Select>
        <template v-if="canEdit">
          <Button text icon="fa-solid fa-plus" label="Add delegation" @click="openDelegation(null)" />
          <Button v-if="current" text icon="fa-solid fa-pen" label="Rename" @click="openDelegation(current)" />
          <Button v-if="current" text severity="danger" icon="fa-solid fa-trash" label="Delete"
            @click="confirm(`Delete the delegation ${current.name} and all ${current.organisationCount} organisation(s) in it?`, removeDelegation)" />
        </template>
      </div>

      <p v-if="!loading && delegations.length === 0" class="hint">
        {{ scopedToOrganisation ? 'Your selected organisation is not in any delegation.' : 'There are no delegations yet.' }}
      </p>

      <div v-if="current && tree" class="layout">
        <div class="tree-panel">
          <Tree :value="treeNodes" selection-mode="single" v-model:selection-keys="selectionKeys" v-model:expanded-keys="expandedKeys"
            @node-select="onSelect" class="w-full" />
        </div>
        <div v-if="selected" class="detail-panel">
          <h3>{{ selected.name }} <small v-if="selected.odsCode">({{ selected.odsCode }})</small></h3>
          <p v-if="!selected.relationshipUuid" class="hint">The root organisation of this delegation.</p>
          <template v-else>
            <div class="flag">
              <Checkbox v-model="flags.createUsers" binary input-id="dlgUsers" :disabled="!canEdit" />
              <label for="dlgUsers">Create users</label>
            </div>
            <div class="flag">
              <Checkbox v-model="flags.createSuperUsers" binary input-id="dlgSuper" :disabled="!canEdit" />
              <label for="dlgSuper">Create super users</label>
            </div>
            <p class="hint">Recorded as in the legacy User Manager; DataSteward does not enforce these flags yet.</p>
          </template>
          <div class="actions">
            <Button v-if="canEdit && selected.relationshipUuid" label="Save" :loading="saving" :disabled="!flagsChanged" @click="saveFlags" />
            <Button text icon="fa-solid fa-users" label="View users at this organisation" @click="viewUsers" />
            <Button v-if="canEdit && selected.relationshipUuid" text severity="danger" icon="fa-solid fa-trash" label="Remove"
              @click="confirm(removeText(), removeSelected)" />
          </div>

          <template v-if="canEdit">
            <h4>Add an organisation below {{ selected.name }}</h4>
            <AutoComplete v-model="newChild" :suggestions="orgSuggestions" option-label="name" force-selection placeholder="Search organisations"
              @complete="searchOrgs($event.query)" style="width: 100%">
              <template #option="{ option }">{{ option.name }} <small v-if="option.odsCode">({{ option.odsCode }})</small></template>
            </AutoComplete>
            <div class="flag">
              <Checkbox v-model="newFlags.createUsers" binary input-id="newUsers" />
              <label for="newUsers">Create users</label>
            </div>
            <div class="flag">
              <Checkbox v-model="newFlags.createSuperUsers" binary input-id="newSuper" />
              <label for="newSuper">Create super users</label>
            </div>
            <div class="actions">
              <Button label="Add child organisation" icon="fa-solid fa-plus" :disabled="!newChild?.uuid" :loading="saving" @click="addChild" />
            </div>
          </template>
        </div>
      </div>
    </template>
  </Card>

  <Dialog v-model:visible="delegationDialog" modal :header="delegationForm.uuid ? 'Rename delegation' : 'Add delegation'" style="width: min(560px, 95vw)">
    <div class="dsm-editor-grid">
      <div class="dsm-field span-full">
        <label for="dlgName">Name <span class="req">*</span></label>
        <InputText id="dlgName" v-model="delegationForm.name" maxlength="100" />
      </div>
      <div v-if="!delegationForm.uuid" class="dsm-field span-full">
        <label for="dlgRoot">Root organisation <span class="req">*</span></label>
        <AutoComplete input-id="dlgRoot" v-model="delegationForm.root" :suggestions="orgSuggestions" option-label="name" force-selection
          placeholder="Search organisations" @complete="searchOrgs($event.query)">
          <template #option="{ option }">{{ option.name }} <small v-if="option.odsCode">({{ option.odsCode }})</small></template>
        </AutoComplete>
      </div>
    </div>
    <template #footer>
      <Button text label="Cancel" @click="delegationDialog = false" />
      <Button label="Save" :loading="saving" @click="saveDelegationForm" />
    </template>
  </Dialog>

  <Dialog v-model:visible="confirmVisible" modal header="Confirm" class="dialog-confirmation" style="width: min(520px, 95vw)">
    <div>{{ confirmText }}</div>
    <template #footer>
      <Button text label="Cancel" @click="confirmVisible = false" />
      <Button severity="danger" label="Remove" :loading="saving" @click="runConfirmed" />
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Card from 'primevue/card'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Tree from 'primevue/tree'
import Checkbox from 'primevue/checkbox'
import AutoComplete from 'primevue/autocomplete'
import Dialog from 'primevue/dialog'
import InputText from 'primevue/inputtext'
import { useToast } from 'primevue/usetoast'
import PageHeader from '@/components/PageHeader.vue'
import { isDataStewardAdmin } from '@/services/admin'
import { accessLevel, state as umState, userManagerActive } from '@/services/userManager'
import { apiErrorDetail } from '@/services/applications'
import * as delegationService from '@/services/delegation.service'
import type { Delegation, DelegationNode } from '@/services/delegation.service'
import * as orgService from '@/services/organisation.service'

interface OrgOption {
  uuid: string
  name: string
  odsCode?: string
}

const toast = useToast()
const router = useRouter()
const canEdit = computed(() => isDataStewardAdmin())
const loading = ref(false)
const saving = ref(false)

const delegations = ref<Delegation[]>([])
const selectedUuid = ref<string | null>(null)
const current = computed(() => delegations.value.find((d) => d.uuid === selectedUuid.value) ?? null)
const tree = ref<DelegationNode | null>(null)
const selected = ref<DelegationNode | null>(null)
const selectionKeys = ref<Record<string, boolean>>({})
const expandedKeys = ref<Record<string, boolean>>({})
const flags = ref({ createUsers: false, createSuperUsers: false })
const flagsChanged = computed(
  () => !!selected.value && (flags.value.createUsers !== selected.value.createUsers || flags.value.createSuperUsers !== selected.value.createSuperUsers),
)
const newChild = ref<OrgOption | null>(null)
const newFlags = ref({ createUsers: true, createSuperUsers: true })
const orgSuggestions = ref<OrgOption[]>([])

/** As legacy: only super users see every delegation; others those of their selected organisation. */
const scopedToOrganisation = computed(() => userManagerActive() && accessLevel() !== 'Super User' && !!umState.selected?.organisationId)

function toTreeNode(n: DelegationNode): any {
  return {
    key: n.organisationId,
    label: n.odsCode ? `${n.name} (${n.odsCode})` : n.name,
    data: n,
    icon: n.relationshipUuid ? 'fa-solid fa-building' : 'fa-solid fa-sitemap',
    children: n.children.map(toTreeNode),
  }
}
const treeNodes = computed(() => (tree.value ? [toTreeNode(tree.value)] : []))

function find(n: DelegationNode | null, orgId: string): DelegationNode | null {
  if (!n) return null
  if (n.organisationId === orgId) return n
  for (const c of n.children) {
    const f = find(c, orgId)
    if (f) return f
  }
  return null
}

function count(n: DelegationNode): number {
  return n.children.reduce((s, c) => s + 1 + count(c), 0)
}

function fail(summary: string, err: any) {
  console.error(summary, err)
  toast.add({ severity: 'error', summary, detail: apiErrorDetail(err, 'delegations'), life: 6000 })
}

async function loadDelegations(keep?: string | null) {
  loading.value = true
  try {
    delegations.value = await delegationService.getDelegations(scopedToOrganisation.value ? umState.selected!.organisationId : undefined)
    selectedUuid.value = delegations.value.find((d) => d.uuid === keep)?.uuid ?? delegations.value[0]?.uuid ?? null
    await loadTree()
  } catch (err) {
    fail('Could not load delegations', err)
  } finally {
    loading.value = false
  }
}

async function loadTree() {
  const keepSelected = selected.value?.organisationId
  tree.value = null
  selected.value = null
  if (!selectedUuid.value) return
  try {
    const res = await delegationService.getTree(selectedUuid.value)
    tree.value = res.tree
    const keys: Record<string, boolean> = { ...expandedKeys.value }
    const expand = (n: DelegationNode) => {
      keys[n.organisationId] = true
      n.children.forEach(expand)
    }
    if (res.tree) expand(res.tree)
    expandedKeys.value = keys
    const again = keepSelected ? find(res.tree, keepSelected) : res.tree
    if (again) select(again)
  } catch (err) {
    fail('Could not load the delegation', err)
  }
}

function select(n: DelegationNode) {
  selected.value = n
  selectionKeys.value = { [n.organisationId]: true }
  flags.value = { createUsers: n.createUsers, createSuperUsers: n.createSuperUsers }
  newChild.value = null
}

function onSelect(node: any) {
  select(node.data as DelegationNode)
}

async function searchOrgs(query: string) {
  try {
    orgSuggestions.value = (await orgService.searchOrganisations(query, 'organisations', 1, 20)).map((o) => ({
      uuid: o.uuid,
      name: o.name,
      odsCode: o.odsCode,
    }))
  } catch {
    orgSuggestions.value = []
  }
}

async function saveFlags() {
  if (!selected.value?.relationshipUuid) return
  saving.value = true
  try {
    await delegationService.setFlags(selected.value.relationshipUuid, flags.value.createUsers, flags.value.createSuperUsers)
    toast.add({ severity: 'success', summary: 'Saved', detail: selected.value.name, life: 3000 })
    await loadTree()
  } catch (err) {
    fail('Not saved', err)
  } finally {
    saving.value = false
  }
}

async function addChild() {
  if (!selected.value || !current.value || !newChild.value?.uuid) return
  saving.value = true
  try {
    const child = newChild.value
    await delegationService.addOrganisation(current.value.uuid, selected.value.organisationId, child.uuid,
      newFlags.value.createUsers, newFlags.value.createSuperUsers)
    toast.add({ severity: 'success', summary: 'Organisation added', detail: child.name, life: 3000 })
    await loadDelegations(current.value.uuid)
  } catch (err) {
    fail('Not added', err)
  } finally {
    saving.value = false
  }
}

function removeText(): string {
  const n = selected.value!
  const below = count(n)
  return below > 0
    ? `Remove ${n.name} from this delegation, together with the ${below} organisation(s) below it?`
    : `Remove ${n.name} from this delegation?`
}

async function removeSelected() {
  const n = selected.value
  if (!n?.relationshipUuid) return
  try {
    await delegationService.removeOrganisation(n.relationshipUuid)
    toast.add({ severity: 'success', summary: 'Removed', detail: n.name, life: 3000 })
    selected.value = null
    await loadDelegations(selectedUuid.value)
  } catch (err) {
    fail('Not removed', err)
  }
}

function viewUsers() {
  if (!selected.value) return
  router.push({ path: '/users', query: { organisationId: selected.value.organisationId } })
}

// ---------------------------------------------------------------- delegation dialog

const delegationDialog = ref(false)
const delegationForm = ref<{ uuid: string; name: string; root: OrgOption | null; rootOrganisation: string }>({
  uuid: '',
  name: '',
  root: null,
  rootOrganisation: '',
})

function openDelegation(d: Delegation | null) {
  delegationForm.value = d
    ? { uuid: d.uuid, name: d.name, root: null, rootOrganisation: d.rootOrganisation }
    : { uuid: '', name: '', root: null, rootOrganisation: '' }
  delegationDialog.value = true
}

async function saveDelegationForm() {
  const f = delegationForm.value
  const root = f.uuid ? f.rootOrganisation : f.root?.uuid
  if (!f.name.trim() || !root) {
    toast.add({ severity: 'error', summary: 'A name and a root organisation are required', life: 4000 })
    return
  }
  saving.value = true
  try {
    const uuid = await delegationService.saveDelegation({ uuid: f.uuid || undefined, name: f.name, rootOrganisation: root })
    delegationDialog.value = false
    toast.add({ severity: 'success', summary: 'Delegation saved', detail: f.name, life: 3000 })
    await loadDelegations(f.uuid || uuid)
  } catch (err) {
    fail('Not saved', err)
  } finally {
    saving.value = false
  }
}

async function removeDelegation() {
  if (!current.value) return
  try {
    const name = current.value.name
    await delegationService.deleteDelegation(current.value.uuid)
    toast.add({ severity: 'success', summary: 'Delegation deleted', detail: name, life: 3000 })
    await loadDelegations(null)
  } catch (err) {
    fail('Not deleted', err)
  }
}

// ---------------------------------------------------------------- confirmation

const confirmVisible = ref(false)
const confirmText = ref('')
let confirmAction: (() => Promise<void>) | null = null

function confirm(text: string, action: () => Promise<void>) {
  confirmText.value = text
  confirmAction = action
  confirmVisible.value = true
}

async function runConfirmed() {
  if (!confirmAction) return
  saving.value = true
  try {
    await confirmAction()
    confirmVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(() => loadDelegations(null))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 0.75rem;
}
.layout {
  display: grid;
  grid-template-columns: minmax(260px, 1fr) minmax(300px, 1fr);
  gap: 1rem;
}
@media (max-width: 900px) {
  .layout {
    grid-template-columns: 1fr;
  }
}
.detail-panel h3 {
  margin: 0 0 0.5rem;
  font-size: 1.05rem;
}
.detail-panel h4 {
  margin: 1.25rem 0 0.5rem;
  font-size: 0.95rem;
}
.flag {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin: 0.4rem 0;
}
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin-top: 0.75rem;
}
.hint {
  font-size: 0.875rem;
  opacity: 0.8;
}
</style>
