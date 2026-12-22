// 시술 목록 (캘린더와 수다방에서 고를 때). 한 번만 불러옴
import { shallowRef } from 'vue'
import { getProcedures } from './api'

export const procedures = shallowRef([])
// [{ category: '리프팅', items: [...] }]
export const procedureGroups = shallowRef([])

export async function loadProcedures() {
  if (procedures.value.length) return
  const list = await getProcedures()
  const groups = new Map()
  for (const p of list) groups.set(p.category, [...(groups.get(p.category) ?? []), p])
  procedureGroups.value = [...groups].map(([category, items]) => ({ category, items }))
  procedures.value = list
}
