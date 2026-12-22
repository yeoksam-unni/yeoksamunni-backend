const MAX_SIZE = 2048 // 폰 사진은 커서 줄여서 보냄

function shrink(img) {
  const scale = Math.min(1, MAX_SIZE / Math.max(img.width, img.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(img.width * scale)
  canvas.height = Math.round(img.height * scale)
  canvas.getContext('2d').drawImage(img, 0, 0, canvas.width, canvas.height)
  return canvas
}

export const toBlob = (img) => new Promise((resolve) => shrink(img).toBlob(resolve, 'image/jpeg', 0.92))
export const toBase64 = (img) => shrink(img).toDataURL('image/jpeg', 0.92).split(',')[1]
