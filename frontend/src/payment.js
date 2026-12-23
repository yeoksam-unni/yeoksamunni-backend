// 크레딧 충전 (토스페이 테스트 결제창)
import { createOrder } from './api'
import { RETURN_KEY, write } from './paymentReturn'

const SDK = 'https://js.tosspayments.com/v2/standard'
const ORDER_KEY = 'payment-order'   // 마지막으로 연 주문. 카드사 앱에서 다른 브라우저로 돌아갔을 때 확인용

let sdk
function loadSdk() {
  sdk ??= new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = SDK
    script.onload = () => resolve(window.TossPayments)
    script.onerror = () => {
      sdk = null // 다시 누르면 새로 받음
      script.remove()
      reject(new Error('결제창을 불러오지 못했어요. 잠시 후 다시 시도해주세요.'))
    }
    document.head.append(script)
  })
  return sdk
}

// 결제창 열기. 끝나면 토스가 successUrl이나 failUrl로 화면을 이동시킴
export async function pay(productCode) {
  const TossPayments = await loadSdk()
  const order = await createOrder(productCode)
  write(() => localStorage, ORDER_KEY, order.orderId)
  // 토스가 주소 뒤에 ?paymentKey=...를 붙이므로 해시(#) 주소 대신 쿼리로 받음
  const back = (result) => `${location.origin}/?pay=${result}`
  await TossPayments(order.clientKey).payment({ customerKey: order.customerKey }).requestPayment({
    method: 'CARD',
    card: { flowMode: 'DIRECT', easyPay: 'TOSSPAY' }, // 결제수단을 고르지 않고 토스페이가 바로 열림
    amount: { currency: 'KRW', value: order.amount },
    orderId: order.orderId,
    orderName: order.orderName,
    successUrl: back('success'),
    failUrl: back('fail'),
  })
}

export function paymentReturn() {
  try { return JSON.parse(sessionStorage.getItem(RETURN_KEY)) } catch { return null }
}

export const lastOrder = () => { try { return localStorage.getItem(ORDER_KEY) } catch { return null } }
export const forgetOrder = () => { try { localStorage.removeItem(ORDER_KEY) } catch { /* 저장소를 못 쓰는 브라우저 */ } }
