// 사진 확대·이동: 두 손가락, 확대한 뒤 한 손가락(마우스) 끌기, PC는 휠. 위치는 사진 틀 크기에 대한 비율
import { computed, ref } from 'vue'

const MAX = 5
const SLOP = 6 // 이만큼(px) 움직이기 전까지는 누르기로 봄

export function useZoom() {
  const scale = ref(1)
  const x = ref(0)
  const y = ref(0)
  const fingers = new Map()
  let moved = false
  let start = null

  const style = computed(() => (scale.value === 1 ? null : { transform: `translate(${x.value * 100}%, ${y.value * 100}%) scale(${scale.value})` }))
  const zoomed = computed(() => scale.value > 1)

  // from에 있던 점이 to로 오도록 확대·이동
  function apply(from, to, ratio) {
    const next = Math.min(MAX, Math.max(1, scale.value * ratio))
    const k = next / scale.value
    const limit = (next - 1) / 2
    const keep = (v) => Math.min(limit, Math.max(-limit, v))
    x.value = keep(to.x - (from.x - x.value) * k)
    y.value = keep(to.y - (from.y - y.value) * k)
    scale.value = next
  }

  // 손가락들의 가운데(틀 중심이 0)와 벌린 거리
  function grip(box) {
    const list = [...fingers.values()]
    const cx = list.reduce((sum, p) => sum + p.x, 0) / list.length
    const cy = list.reduce((sum, p) => sum + p.y, 0) / list.length
    return {
      x: (cx - box.left) / box.width - 0.5,
      y: (cy - box.top) / box.height - 0.5,
      gap: list.length > 1 ? Math.hypot(list[0].x - list[1].x, list[0].y - list[1].y) : 0,
    }
  }

  const on = {
    pointerdown(event) {
      if (!fingers.size) { moved = false; start = { x: event.clientX, y: event.clientY } }
      if (fingers.size < 2) fingers.set(event.pointerId, { x: event.clientX, y: event.clientY })
    },
    pointermove(event) {
      if (!fingers.has(event.pointerId)) return
      const box = event.currentTarget.getBoundingClientRect()
      const before = grip(box)
      fingers.set(event.pointerId, { x: event.clientX, y: event.clientY })
      if (!moved && fingers.size < 2 && Math.hypot(event.clientX - start.x, event.clientY - start.y) < SLOP) return
      moved = true
      const after = grip(box)
      apply(before, after, before.gap ? after.gap / before.gap : 1)
    },
    pointerup: lift,
    pointercancel: lift,
    pointerleave: lift,
    wheel(event) {
      event.preventDefault()
      const box = event.currentTarget.getBoundingClientRect()
      const at = { x: (event.clientX - box.left) / box.width - 0.5, y: (event.clientY - box.top) / box.height - 0.5 }
      apply(at, at, Math.exp(-event.deltaY * (event.ctrlKey ? 0.01 : 0.002)))
    },
  }
  function lift(event) { fingers.delete(event.pointerId) }

  // 끌거나 벌린 뒤 손을 뗄 때 부위가 눌리지 않게
  function onClickCapture(event) {
    if (moved) { event.stopPropagation(); event.preventDefault() }
    moved = false
  }
  function reset() { scale.value = 1; x.value = y.value = 0 }

  return { style, zoomed, on, onClickCapture, reset }
}
