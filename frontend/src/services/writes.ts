import { api } from './apiClient'
import type { JsonDocumentation, JsonPurpose } from './dsa.service'

/** The DSM item kinds that share the create/update, relationship, delete and document endpoints. */
export type ItemKind = 'dpa' | 'dsa' | 'project' | 'cohort' | 'dataSet' | 'region'

/** Create (no uuid: returns the new uuid) or update (uuid: returns it) an item's own fields: POST /<kind>. */
export async function saveItem(kind: ItemKind, item: object): Promise<string> {
  const res = await api.post(`/${kind}`, item)
  return res.data
}

/**
 * Replace some of an item's relationships: POST /<kind>/updateMappings. Each map or list sent replaces that
 * relationship; ones left out are unchanged.
 */
export async function updateMappings(
  kind: ItemKind,
  body: {
    uuid: string
    [relationship: string]: Record<string, string> | JsonPurpose[] | DocumentRef[] | string | undefined
  },
): Promise<string> {
  const res = await api.post(`/${kind}/updateMappings`, body)
  return res.data
}

/** Delete items with their links (admin-only): DELETE /<kind>?uuids=… */
export async function deleteItems(kind: ItemKind, uuids: string[]): Promise<void> {
  const params = new URLSearchParams()
  for (const uuid of uuids) params.append('uuids', uuid)
  await api.delete(`/${kind}?${params.toString()}`)
}

/** A document kept on an item: only its uuid is needed (the server never re-reads the file data). */
export type DocumentRef = Pick<JsonDocumentation, 'uuid'>

/** Attach an uploaded document (fileData is a data: URL, as the original DSM stored it). Returns its uuid. */
export async function addDocument(
  kind: 'dpa' | 'dsa' | 'project',
  uuid: string,
  doc: { filename: string; title?: string; fileData: string },
): Promise<string> {
  const res = await api.post(`/${kind}/addDocument`, doc, { params: { uuid } })
  return res.data
}

/** The largest file the documentation column (mediumtext, 16 MiB) holds once base64-encoded: 12 MB. */
export const MAX_DOCUMENT_BYTES = 12_000_000
