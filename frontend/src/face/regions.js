// AI가 준 부위 그림(regions PNG)과 색 표(labels) → 부위별 테두리 점
// 색 표는 AI 레포의 labelmap.txt에서 옴: { cheek: [133, 44, 226], ... }
import { loadImage } from '../design'

// 라벨 이름이 백엔드 region.code와 다른 것만 적음
const CODES = { mouth: 'lips', chin: 'jaw' }
const MIN_SHARE = 0.0002 // 사진의 0.02%보다 작은 조각은 잡티로 보고 버림
const POINTS = 48        // 테두리 하나를 이루는 점 개수

// 결과: { cheek: [[[x, y], ...], [[x, y], ...]] } 좌표는 사진 비율(0~1)
export async function readRegions(regions, labels) {
  if (!regions || !labels) return {}
  const img = await loadImage('data:image/png;base64,' + regions)
  const canvas = document.createElement('canvas')
  canvas.width = img.width
  canvas.height = img.height
  const ctx = canvas.getContext('2d', { willReadFrequently: true })
  ctx.drawImage(img, 0, 0)
  return traceRegions(ctx.getImageData(0, 0, img.width, img.height), labels)
}

export function traceRegions({ data, width, height }, labels) {
  const names = Object.keys(labels)
  const numbers = new Map(names.map((name, i) => [colorKey(...labels[name]), i + 1]))
  const cells = new Uint8Array(width * height) // 0은 배경, 나머지는 라벨 번호
  for (let i = 0; i < cells.length; i++) {
    cells[i] = numbers.get(colorKey(data[i * 4], data[i * 4 + 1], data[i * 4 + 2])) ?? 0
  }

  const result = {}
  const seen = new Uint8Array(cells.length)
  for (let i = 0; i < cells.length; i++) {
    if (!cells[i] || seen[i]) continue
    // 위에서부터 훑으므로 i는 항상 이 조각의 맨 윗줄 왼쪽 점
    if (fill(cells, seen, i, width) < cells.length * MIN_SHARE) continue
    const name = names[cells[i] - 1]
    const code = CODES[name] ?? name
    const line = resample(smooth(outline(cells, i, width, height)), POINTS)
    ;(result[code] ??= []).push(line.map(([x, y]) => [(x + 0.5) / width, (y + 0.5) / height]))
  }
  return result
}

const colorKey = (r, g, b) => (r << 16) | (g << 8) | b

// 이어진 조각 하나를 표시하고 넓이를 돌려줌 (대각선도 이어진 것으로 봄)
function fill(cells, seen, start, width) {
  const label = cells[start]
  const stack = [start]
  seen[start] = 1
  let size = 0
  while (stack.length) {
    const at = stack.pop()
    const x = at % width
    size++
    for (let dy = -1; dy <= 1; dy++) {
      for (let dx = -1; dx <= 1; dx++) {
        const next = at + dy * width + dx
        if (x + dx < 0 || x + dx >= width || cells[next] !== label || seen[next]) continue
        seen[next] = 1
        stack.push(next)
      }
    }
  }
  return size
}

// 조각의 바깥 테두리를 시계 방향으로 따라감 (Moore 방식)
const AROUND = [[1, 0], [1, 1], [0, 1], [-1, 1], [-1, 0], [-1, -1], [0, -1], [1, -1]]
function outline(cells, start, width, height) {
  const label = cells[start]
  const inside = (x, y) => x >= 0 && y >= 0 && x < width && y < height && cells[y * width + x] === label
  const line = []
  let x = start % width
  let y = Math.floor(start / width)
  let dir = 0
  let first = -1
  for (let limit = cells.length; limit > 0; limit--) {
    let next = -1
    for (let k = 0; k < 8; k++) {
      const d = (dir + 5 + k) % 8 // 들어온 방향의 바깥쪽부터 돌면서 찾음
      if (inside(x + AROUND[d][0], y + AROUND[d][1])) { next = d; break }
    }
    if (next < 0) return [[x, y]]
    if (y * width + x === start) {
      if (next === first) break // 시작점에서 같은 방향으로 다시 나가면 한 바퀴 돈 것
      if (first < 0) first = next
    }
    line.push([x, y])
    x += AROUND[next][0]
    y += AROUND[next][1]
    dir = next
  }
  return line
}

// 삐뚤한 테두리를 둥글게 다듬음: 점마다 앞뒤 이웃과 평균 내기를 3번
const SOFT = 0.02 // 평균 낼 이웃 범위 (둘레의 2%). 크면 더 둥글어짐
function smooth(line) {
  const n = line.length
  const r = Math.round(n * SOFT)
  for (let pass = 0; pass < 3; pass++) {
    line = line.map((_, i) => {
      let x = 0
      let y = 0
      for (let k = -r; k <= r; k++) {
        const p = line[(i + k + n) % n]
        x += p[0]
        y += p[1]
      }
      return [x / (2 * r + 1), y / (2 * r + 1)]
    })
  }
  return line
}

// 테두리를 같은 간격의 점 count개로 줄임
function resample(line, count) {
  if (line.length <= count) return line
  return Array.from({ length: count }, (_, i) => line[Math.floor((i * line.length) / count)])
}
