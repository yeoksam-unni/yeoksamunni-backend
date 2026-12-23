import { areaPath } from './areas'

// 얼굴 좌표(정사각형 0~1) 중 화면에 보이는 3:4 부분. 이마 위부터 턱 아래까지 들어옴 (얼굴 위치는 areas.js의 fitCrop)
export const VIEW = { x: 0.23, y: 0.1, w: 0.54, h: 0.72 }

// 3:4 캔버스에 사진을 그림. crop(얼굴 위치와 크기)이 있으면 얼굴에 맞추고, 부위를 나누기 전이면 사진 전체가 보이게 함
export function drawPhoto(canvas, img, crop) {
  const ctx = canvas.getContext('2d')
  const { width, height } = canvas
  ctx.clearRect(0, 0, width, height)
  if (!crop) {
    const k = Math.min(width / img.width, height / img.height)
    ctx.drawImage(img, (width - img.width * k) / 2, (height - img.height * k) / 2, img.width * k, img.height * k)
    return
  }
  const unit = height / VIEW.h
  const k = crop.zoom / Math.min(img.width, img.height)
  const w = img.width * k
  const h = img.height * k
  ctx.drawImage(img, ((1 - w) / 2 + crop.x - VIEW.x) * unit, ((1 - h) / 2 + crop.y - VIEW.y) * unit, w * unit, h * unit)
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
