// 사진을 백엔드로 보내 AI가 얼굴 위 468개 점을 찾게 함 (Vue → Spring → Python AI)
import { analyzeFace } from '../api'
import { buildFace } from './areas'
import { toBlob } from './photo'
import { readRegions } from './regions'

// 결과: 부위 나누기와 보정에 필요한 값
export async function detectFace(img) {
  const { image, width, height, landmarks, depth, regions, labels } = await analyzeFace(await toBlob(img))
  const marks = landmarks.map(([x, y]) => [x / width, y / height])
  const aiAreas = await readRegions(regions, labels)
  return {
    photo: image,       // 얼굴 주변만 자른 사진 (base64). 보정할 때 다시 보냄
    landmarks,
    depth,
    width,
    height,
    ...buildFace(marks, { width, height }, aiAreas),
  }
}
