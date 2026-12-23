// 결제창에서 돌아온 주소(/?pay=success&paymentKey=...)면 값을 챙기고 결과 화면 주소로 바꿈
// 라우터는 import되는 순간 주소를 읽으므로, main.js에서 이 파일을 가장 먼저 불러와야 함
export const RETURN_KEY = 'payment-return' // 새로고침해도 결과를 다시 볼 수 있게 이 탭에 남김

export function write(storage, key, value) {
  try { storage().setItem(key, value) } catch { /* 저장소를 못 쓰는 브라우저 */ }
}

const query = new URLSearchParams(location.search)
if (query.has('pay')) {
  write(() => sessionStorage, RETURN_KEY, JSON.stringify(Object.fromEntries(query)))
  history.replaceState(null, '', '/#/pay')
}
