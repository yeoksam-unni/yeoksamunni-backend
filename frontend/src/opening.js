// 오프닝의 사진과 문구는 여기서만 관리

// public/opening/ 의 1.jpg부터 번호 순서대로 보여줌 (없는 번호는 건너뜀, 최대 20장). 한 장도 없으면 실루엣을 씀
// 홀수 번호 = 레퍼런스 사진, 짝수 2~12와 13·14 = AI로 만든 가상 인물 사진
const PHOTOS = Array.from({ length: 20 }, (_, i) => `/opening/${i + 1}.jpg`)
const PLACEHOLDERS = Array.from({ length: 8 }, (_, i) => `/opening/placeholder-${i + 1}.svg`)

export const LINE = '남의 얼굴 말고, 내 얼굴의 추구미'

// 글자마다 조합되는 순서
export const BRAND = [['ㅇ', '여', '역'], ['ㅅ', '사', '삼'], ['ㅇ', '어', '언'], ['ㄴ', '니']]

// 미리 불러와서 성공한 사진 주소만 순서대로 돌려줌. 느린 사진은 3초까지만 기다림
export async function loadPhotos() {
  const photos = await loaded(PHOTOS)
  return photos.length ? photos : loaded(PLACEHOLDERS)
}

async function loaded(urls) {
  const results = await Promise.all(urls.map((url) => new Promise((resolve) => {
    const img = new Image()
    img.onerror = () => resolve(null)
    img.onload = () => img.decode().then(() => resolve(url), () => resolve(null)) // 빨리 넘겨도 깜빡이지 않게 미리 풀어둠
    setTimeout(() => resolve(null), 3000)
    img.src = url
  })))
  return results.filter(Boolean)
}

// 이 탭에서 처음 보는지. 저장소를 못 쓰는 브라우저에서는 새로고침할 때마다 다시 보임
const KEY = 'opening-seen'
export function firstOpening() {
  try {
    if (sessionStorage.getItem(KEY)) return false
    sessionStorage.setItem(KEY, '1')
  } catch { /* 기록하지 못해도 화면은 보여줌 */ }
  return true
}

// 오프닝을 처음부터 다시 보여줌 (탈퇴한 뒤)
export function forgetOpening() {
  try { sessionStorage.removeItem(KEY) } catch { /* 저장소를 못 쓰면 원래 매번 보임 */ }
}
