// 크레딧 충전 (토스페이먼츠 테스트 결제창)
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

// 토스 결제창(결제창형)을 띄움. 결제수단을 고르고 인증이 끝나면 토스가 successUrl이나 failUrl로 화면을 이동시킴
// 결제하지 않고 창을 닫으면 끝나고, 결제할 수 없으면 창을 닫고 오류를 던짐
let closeWindow = null
export async function pay(productCode) {
  const TossPayments = await loadSdk()
  const order = await createOrder(productCode)
  write(() => localStorage, ORDER_KEY, order.orderId)

  const widgets = TossPayments(order.clientKey).widgets({ customerKey: order.customerKey })
  await widgets.setAmount({ currency: 'KRW', value: order.amount })
  const paymentWindow = await widgets.renderPaymentWindow({
    orderName: order.orderName,
    variantKey: { paymentMethod: 'DEFAULT', agreement: 'AGREEMENT' },
  })
  // 토스가 주소 뒤에 ?paymentKey=...를 붙이므로 해시(#) 주소 대신 쿼리로 받음
  const back = (result) => `${location.origin}/?pay=${result}`
  try {
    await new Promise((resolve, reject) => {
      closeWindow = resolve
      paymentWindow.on('cancel', resolve)
      paymentWindow.on('paymentRequest', () => widgets.requestPayment({
        orderId: order.orderId,
        orderName: order.orderName,
        successUrl: back('success'),
        failUrl: back('fail'),
      }).catch((e) => {
        // 토스페이 등을 닫은 것이면 결제창은 그대로 두고 다른 수단을 고르게 함
        if (!['USER_CANCEL', 'PAY_PROCESS_CANCELED'].includes(e.code)) reject(e)
      }))
    })
  } finally {
    closeWindow = null
    await paymentWindow.destroy().catch(() => {}) // 이미 닫혔으면 그만
  }
}

// 뒤로가기를 누르면 화면은 그대로 두고 결제창만 닫음
export const payOpen = () => !!closeWindow
export const closePay = () => closeWindow?.()

export function paymentReturn() {
  try { return JSON.parse(sessionStorage.getItem(RETURN_KEY)) } catch { return null }
}

export const lastOrder = () => { try { return localStorage.getItem(ORDER_KEY) } catch { return null } }
export const forgetOrder = () => { try { localStorage.removeItem(ORDER_KEY) } catch { /* 저장소를 못 쓰는 브라우저 */ } }
