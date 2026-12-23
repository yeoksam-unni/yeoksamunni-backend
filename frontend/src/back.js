// 뒤로가기와 이력(history). 브라우저 이력은 여기서만 직접 다룸
import { onBeforeUnmount, onMounted } from 'vue'
import { createWebHashHistory } from 'vue-router'

// 주소가 /#/login 형태. Spring static에 넣어도 추가 설정 없이 새로고침이 됨
export const appHistory = createWebHashHistory()

const spot = () => history.state?.position ?? 0
const pathOnly = (path) => path?.split('?')[0]

const visited = new Map() // 이력 위치 → 주소
const tops = new Map()    // 이력 위치 → 스크롤 위치
let now = spot()
let pop = null            // 브라우저 뒤로·앞으로 이동 중이면 'back' | 'forward'

// 라우터보다 먼저 등록해야 아래 guard가 볼 수 있음
appHistory.listen((to, from, info) => { pop = info.delta > 0 ? 'forward' : 'back' })

export function goBack(router, fallback = '/') {
  if (history.state?.back) router.back()
  else router.replace(fallback)
}

// path가 지나온 이력에 있으면 거기로 되돌아가고(이력이 쌓이지 않게), 없으면 새로 이동
export function returnTo(router, path, how = 'push') {
  if (router.currentRoute.value.path === path) return
  for (let i = now - 1; i >= 0; i--) {
    if (pathOnly(visited.get(i)) === path) return router.go(i - now)
  }
  if (pathOnly(history.state?.back) === path) return router.back()
  return router[how](path)
}

/* 뒤로가기로 닫을 것: 열려 있는 dialog는 자동으로, 그 밖의 입력 창은 useBackClose로 등록 */
const layers = []
export function useBackClose(isOpen, close) {
  const layer = { isOpen, close }
  onMounted(() => layers.push(layer))
  onBeforeUnmount(() => layers.splice(layers.indexOf(layer), 1))
}

function closeTop() {
  const dialog = [...document.querySelectorAll('dialog[open]')].at(-1)
  if (dialog) {
    dialog.dispatchEvent(new Event('cancel', { cancelable: true })) // Esc와 같은 처리
    if (dialog.open) dialog.close()
    return true
  }
  const layer = layers.findLast((l) => l.isOpen())
  layer?.close()
  return !!layer
}

/* 저장하지 않은 내용: 화면을 나가기 전에 물어봄 */
const drafts = new Set()
export function useUnsaved(isDirty, message) {
  const draft = { isDirty, message }
  onMounted(() => drafts.add(draft))
  onBeforeUnmount(() => drafts.delete(draft))
}
// 화면을 옮겨도 남아 있고 새로고침할 때만 사라지는 것 (얼굴 디자인)
const kept = []
export const keepOnReload = (isDirty) => kept.push(isDirty)

let leaving = false
export const allowLeave = (value) => { leaving = value } // 이미 물어봤거나(결제) 로그인이 끝난 경우
window.addEventListener('beforeunload', (event) => {
  if (!leaving && ([...drafts].some((d) => d.isDirty()) || kept.some((isDirty) => isDirty()))) event.preventDefault()
})

/* 로그인·가입 화면을 지나면 이력에서 지움. 뒤로가기로 다시 나오지 않게 */
let authStart = null
let cameFrom = null // 둘러보기 중에 가입하러 온 화면
export async function leaveAuth(router, next, done) {
  const target = next ?? cameFrom
  let start = authStart === null ? now : authStart - (!next && cameFrom ? 1 : 0)
  while (start > 0 && pathOnly(visited.get(start - 1)) === pathOnly(target ?? '/')) start-- // 같은 화면이 두 번 쌓이지 않게
  const delta = start - now
  if (delta < 0) {
    await new Promise((resolve) => {
      window.addEventListener('popstate', resolve, { once: true })
      setTimeout(resolve, 500)
      appHistory.go(delta, false) // 화면은 바꾸지 않고 위치만 옮김
    })
  }
  done()
  await router.replace(target ?? '/')
}

export function setupBack(router) {
  let popped = false
  router.beforeEach((to, from) => {
    const back = pop === 'back'
    popped = !!pop
    pop = null
    if (back && closeTop()) return false
    if (to.path !== from.path && !leaving) {
      for (const draft of drafts) if (draft.isDirty() && !confirm(draft.message)) return false
    }
    tops.set(now, document.querySelector('.scroll')?.scrollTop ?? 0)
  })

  router.afterEach((to, from, failure) => {
    if (failure) return
    const moved = spot() !== now // replace면 자리가 그대로
    now = spot()
    visited.set(now, to.fullPath)
    if (to.meta.guest && !from.meta.guest) {
      authStart = now
      cameFrom = !popped && moved && from.matched.length && !from.meta.open ? from.fullPath : null
    }
    if (popped && tops.get(now)) restore(tops.get(now), now)
  })
}

// 목록을 다시 불러오는 동안 잠깐 기다렸다가 보던 위치로
function restore(top, place, until = Date.now() + 1500) {
  if (place !== now || Date.now() > until) return
  const box = document.querySelector('.scroll')
  if (box && box.scrollHeight - box.clientHeight >= top) box.scrollTop = top
  else requestAnimationFrame(() => restore(top, place, until))
}
