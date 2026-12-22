import { areaPath } from './areas'

// 정사각형 캔버스에 사진을 그림. crop은 얼굴이 가운데 오도록 맞춘 위치와 크기
export function drawPhoto(canvas, img, crop = { zoom: 1, x: 0, y: 0 }) {
  const ctx = canvas.getContext('2d')
  const n = canvas.width
  const scale = (n / Math.min(img.width, img.height)) * crop.zoom
  const w = img.width * scale
  const h = img.height * scale
  ctx.fillStyle = '#1B2022'
  ctx.fillRect(0, 0, n, n)
  ctx.drawImage(img, (n - w) / 2 + crop.x * n, (n - h) / 2 + crop.y * n, w, h)
}

// 브러시 필터(주름, 모공, 흉터)는 칠한 곳에만 적용됨
// TODO 손으로 칠하는 기능이 생기기 전까지는 그 필터의 부위 전체를 칠한 것으로 보냄
export function regionMask(face, codes) {
  const canvas = document.createElement('canvas')
  canvas.width = face.width
  canvas.height = face.height
  const ctx = canvas.getContext('2d')
  // 화면 좌표(0~1000) → 사진 픽셀
  const k = face.crop.zoom / Math.min(face.width, face.height)
  const left = (1 - face.width * k) / 2 + face.crop.x
  const top = (1 - face.height * k) / 2 + face.crop.y
  ctx.setTransform(1 / (1000 * k), 0, 0, 1 / (1000 * k), -left / k, -top / k)
  for (const code of codes) {
    for (const area of face.areas[code] ?? []) ctx.fill(new Path2D(areaPath(area)))
  }
  return canvas.toDataURL('image/png').split(',')[1]
}
