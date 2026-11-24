import type { Ref } from 'vue'
import { useToast } from 'primevue/usetoast'
import type { JsonDocumentation, JsonPurpose } from './dsa.service'
import { addDocument, updateMappings } from './writes'
import { writeErrorDetail } from './admin'

/**
 * Save handlers for the purposes / benefits (BasicTable `changed`) and documents (DocumentTable `addDocument` /
 * `removeDocuments`) tabs of a DPA, DSA or project page. Each save is followed by a reload of that tab.
 */
export function useAttachments(
  kind: 'dpa' | 'dsa' | 'project',
  what: string,
  uuid: () => string | undefined,
  tabs: {
    purposes?: { list: Ref<JsonPurpose[]>; reload: (uuid: string) => Promise<JsonPurpose[]> }
    benefits?: { list: Ref<JsonPurpose[]>; reload: (uuid: string) => Promise<JsonPurpose[]> }
    documents: { list: Ref<JsonDocumentation[]>; reload: (uuid: string) => Promise<JsonDocumentation[]> }
  },
) {
  const toast = useToast()

  function failed(err: unknown) {
    console.error(`Failed to update ${what}`, err)
    toast.add({ severity: 'error', summary: 'Not saved', detail: writeErrorDetail(err, what), life: 5000 })
  }

  /** BasicTable `changed`: save the whole new purposes (or benefits) list. */
  async function savePurposes(type: 'purposes' | 'benefits', list: JsonPurpose[], summary: string) {
    const id = uuid()
    const tab = tabs[type]
    if (!id || !tab) return
    try {
      await updateMappings(kind, {
        uuid: id,
        [type]: list.map((p) => ({ uuid: p.uuid, title: p.title, detail: p.detail ?? '' }) as JsonPurpose),
      })
    } catch (err) {
      failed(err)
      return
    }
    tab.list.value = await tab.reload(id)
    toast.add({ severity: 'success', summary: summary.charAt(0).toUpperCase() + summary.slice(1), life: 3000 })
  }

  /** DocumentTable `addDocument`. */
  async function addDoc(doc: { filename: string; title?: string; fileData: string }, done: (ok: boolean) => void) {
    const id = uuid()
    if (!id) return done(false)
    try {
      await addDocument(kind, id, doc)
    } catch (err) {
      failed(err)
      return done(false)
    }
    tabs.documents.list.value = await tabs.documents.reload(id)
    toast.add({ severity: 'success', summary: 'Document uploaded', detail: doc.filename, life: 3000 })
    done(true)
  }

  /** DocumentTable `removeDocuments`: keep only these (by uuid). */
  async function removeDocs(keep: JsonDocumentation[], removed: number) {
    const id = uuid()
    if (!id) return
    try {
      await updateMappings(kind, { uuid: id, documentations: keep.map((d) => ({ uuid: d.uuid })) })
    } catch (err) {
      failed(err)
      return
    }
    tabs.documents.list.value = await tabs.documents.reload(id)
    toast.add({ severity: 'success', summary: 'Removed', detail: `${removed} document(s) removed.`, life: 3000 })
  }

  return { savePurposes, addDoc, removeDocs }
}
