// 얼굴 점 468개 → 부위 구역. key는 백엔드 region.code와 같아야 함
// AI가 부위(regions)를 보내면 그것을 쓰고, 여기 값은 없는 부위(얼굴 전체 등)에만 씀
// 숫자는 MediaPipe 점 번호. 좌우로 나뉜 부위는 배열이 2개
const AREAS = {
  forehead: [[103, 67, 109, 10, 338, 297, 332, 293, 334, 296, 336, 9, 107, 66, 105, 63]],
  glabella: [[107, 9, 336, 285, 417, 168, 193, 55]],
  temple: [[54, 21, 162, 127, 34, 143, 156, 70, 63, 68], [284, 251, 389, 356, 264, 372, 383, 300, 293, 298]],
  eye: [[130, 25, 110, 24, 23, 22, 26, 112, 243, 190, 56, 28, 27, 29, 30, 247], [359, 255, 339, 254, 253, 252, 256, 341, 463, 414, 286, 258, 257, 259, 260, 467]],
  nose: [[168, 193, 245, 188, 174, 217, 209, 129, 64, 98, 97, 2, 326, 327, 294, 358, 429, 437, 399, 412, 465, 417]],
  cheek: [[116, 117, 118, 119, 100, 142, 203, 206, 216, 212, 214, 192, 213, 177, 137, 227], [345, 346, 347, 348, 329, 371, 423, 426, 436, 432, 434, 416, 433, 401, 366, 447]],
  lips: [[61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291, 409, 270, 269, 267, 0, 37, 39, 40, 185]],
  jaw: [[58, 172, 136, 150, 149, 176, 148, 152, 377, 400, 378, 379, 365, 397, 288, 433, 416, 434, 432, 422, 406, 313, 18, 83, 182, 202, 212, 214, 192, 213]],
  face: [[10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400, 377, 152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109]],
}

// AI가 찾는 이마 윗선은 머리선보다 낮아서 조금 올림
const LIFT = { 67: 0.6, 109: 0.9, 10: 1, 338: 0.9, 297: 0.6, 103: 0.2, 332: 0.2 }

// 사진 좌표(0~1) → 정사각형 화면 좌표(0~1)
function place([x, y], img, crop) {
  const k = crop.zoom / Math.min(img.width, img.height)
  const w = img.width * k
  const h = img.height * k
  return [(1 - w) / 2 + crop.x + x * w, (1 - h) / 2 + crop.y + y * h]
}

// 얼굴이 항상 같은 크기로 가운데에 오도록 맞춤
function fitCrop(marks, img) {
  const size = Math.min(img.width, img.height)
  const dx = ((marks[152][0] - marks[10][0]) * img.width) / size
  const dy = ((marks[152][1] - marks[10][1]) * img.height) / size
  const crop = { zoom: 0.459 / Math.hypot(dx, dy), x: 0, y: 0 }
  const top = place(marks[10], img, crop)
  const bottom = place(marks[152], img, crop)
  return { ...crop, x: 0.5 - (top[0] + bottom[0]) / 2, y: 0.4705 - (top[1] + bottom[1]) / 2 }
}

// AI가 나눈 이마도 머리선 아래에서 끝나면 윗부분을 올림 (아래 눈썹 쪽은 그대로)
// 앞머리로 이마가 여러 조각이 되기도 해서, 조각마다가 아니라 이마 전체 높이로 판단함
function liftForehead(pieces, top, tall) {
  const ys = pieces.flat().map((p) => p[1])
  const min = Math.min(...ys)
  if (min < top - tall * 0.03) return pieces // 머리선까지 찾은 것이면 그대로 씀
  const mid = (min + Math.max(...ys)) / 2
  return pieces.map((area) => area.map(([x, y]) => {
    const t = Math.max(0, (mid - y) / (mid - min))
    return [x, y - tall * 0.11 * t * t * (3 - 2 * t)] // 꺾이지 않게 서서히 올림
  }))
}

// aiAreas: AI가 나눈 부위 (readRegions 결과). 없으면 얼굴 점으로 그림
export function buildFace(marks, img, aiAreas = {}) {
  const crop = fitCrop(marks, img)
  const points = marks.map((p) => place(p, img, crop))
  const tall = points[152][1] - points[10][1]
  const areas = {}
  for (const [code, list] of Object.entries(AREAS)) {
    if (aiAreas[code]) {
      const placed = aiAreas[code].map((area) => area.map((p) => place(p, img, crop)))
      areas[code] = code === 'forehead' ? liftForehead(placed, points[10][1], tall) : placed
      continue
    }
    areas[code] = list.map((numbers) => numbers.map((n) => {
      const lift = code === 'forehead' || code === 'face' ? tall * 0.11 * (LIFT[n] ?? 0) : 0
      return [points[n][0], points[n][1] - lift]
    }))
  }
  return { crop, points, areas }
}

// 점들을 부드러운 닫힌 곡선으로 이은 SVG path (0~1000 좌표)
export function areaPath(area) {
  const at = (i) => area[(i + area.length) % area.length]
  const f = (v) => (v * 1000).toFixed(1)
  const t = 0.16
  const curves = area.map((p, i) => {
    const a = at(i - 1), b = at(i + 1), c = at(i + 2)
    return `C${f(p[0] + (b[0] - a[0]) * t)} ${f(p[1] + (b[1] - a[1]) * t)} ${f(b[0] - (c[0] - p[0]) * t)} ${f(b[1] - (c[1] - p[1]) * t)} ${f(b[0])} ${f(b[1])}`
  })
  return `M${f(area[0][0])} ${f(area[0][1])}${curves.join('')}Z`
}
