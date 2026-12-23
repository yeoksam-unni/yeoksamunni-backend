// 처음 열린 주소를 정리함. 라우터는 import되는 순간 주소를 읽으므로, main.js에서 이 파일을 가장 먼저 불러와야 함
// 1. 결제창에서 돌아온 주소(/?pay=success&paymentKey=...)면 값을 챙기고 결과 화면으로 바꿈
// 2. 메일 링크나 홈 화면 앱처럼 뒤로 갈 곳이 없이 열렸으면, 뒤로가기가 홈으로 가게 함
export const RETURN_KEY = 'payment-return' // 새로고침해도 결과를 다시 볼 수 있게 이 탭에 남김

export function write(storage, key, value) {
  try { storage().setItem(key, value) } catch { /* 저장소를 못 쓰는 브라우저 */ }
}

// 지금 이력 자리부터 paths를 차례로 쌓음. 마지막이 보이는 화면. state는 vue-router가 쓰는 모양
function stack(paths) {
  const start = history.length - 1
  paths.forEach((path, i) => {
    const state = { back: paths[i - 1] ?? null, current: path, forward: paths[i + 1] ?? null, replaced: i === 0, position: start + i, scroll: null }
    history[i ? 'pushState' : 'replaceState'](state, '', '/#' + path)
  })
}

const query = new URLSearchParams(location.search)
const path = location.hash.slice(1) || '/'
const alone = history.length === 1 || navigator.standalone || window.matchMedia('(display-mode: standalone)').matches
if (query.has('pay')) {
  write(() => sessionStorage, RETURN_KEY, JSON.stringify(Object.fromEntries(query)))
  stack(['/', '/credits', '/pay']) // 뒤로가기를 눌러도 토스 화면으로 돌아가지 않게
} else if (!history.state && alone && path !== '/') {
  stack(['/', path])
}
