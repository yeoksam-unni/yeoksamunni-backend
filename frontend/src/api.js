// 백엔드 호출은 모두 여기를 거침

// 로그인 시간이 끝났을 때 할 일. router.js에서 넣어줌
// onJoinNeeded: 게스트가 쓸 수 없는 기능일 때
// onCreditShort: 크레딧이 부족할 때
export const session = { onExpired: () => {}, onJoinNeeded: () => {}, onCreditShort: () => {} }

async function request(method, url, body, extraHeaders = {}) {
  const isForm = body instanceof FormData
  let res
  try {
    res = await fetch('/api' + url, {
      method,
      // 사진(FormData)은 브라우저가 형식을 알아서 붙임
      headers: { ...(body && !isForm ? { 'Content-Type': 'application/json' } : {}), ...extraHeaders },
      body: body && !isForm ? JSON.stringify(body) : body,
    })
  } catch {
    throw new Error('서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.')
  }

  // 로그아웃(204)처럼 내용이 없는 응답도 있음
  const data = await res.json().catch(() => null)

  if (!res.ok) {
    if (data?.code === 'UNAUTHORIZED' && url !== '/members/me') session.onExpired()
    if (data?.code === 'GUEST_LIMIT' || data?.code === 'MEMBER_ONLY') session.onJoinNeeded(data.message)
    if (data?.code === 'CREDIT_SHORT') session.onCreditShort(data.message)
    // 백엔드 ErrorResponse: { code, message }
    const error = new Error(data?.message ?? '서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.')
    error.status = res.status
    error.code = data?.code
    throw error
  }
  return data
}

// 회원
export const sendEmailCode = (email, purpose) => request('POST', '/auth/email/send', { email, purpose })
export const getEmailStatus = () => request('GET', '/auth/email/status') // 이 세션에서 마지막으로 보낸 메일
export const verifyEmailCode = (email, purpose, code) => request('POST', '/auth/email/verify', { email, purpose, code })
export const signup = (form) => request('POST', '/members/signup', form)
export const login = (form) => request('POST', '/members/login', form)
export const resetPassword = (password) => request('POST', '/members/password/reset', { password })
export const startGuest = () => request('POST', '/members/guest')
export const logout = () => request('POST', '/members/logout')
export const getMe = () => request('GET', '/members/me')
export const getPhone = () => request('GET', '/members/me/phone')
export const withdraw = (password) => request('POST', '/members/me/withdraw', { password })
export const updatePhone = (phone) => request('PUT', '/members/me/phone', { phone })

// 부위·필터·시술 목록
export const getRegions = () => request('GET', '/catalog/regions')
export const getProcedures = () => request('GET', '/catalog/procedures')

// AI (Spring이 Python AI 서버로 넘김)
export function analyzeFace(photo) {
  const form = new FormData()
  form.append('photo', photo, 'photo.jpg')
  return request('POST', '/faces/analyze', form)
}
export const renderFace = (body) => request('POST', '/faces/render', body)
export const startFromChugumi = (body) => request('POST', '/faces/chugumi', body)
export const readFortune = (body) => request('POST', '/faces/fortune', body)

// 리포트
// requestKey: 같은 키로 여러 번 보내도 서버가 리포트를 하나만 만듦
export const createReport = (body, requestKey) => request('POST', '/reports', body, { 'Idempotency-Key': requestKey })
export const getReports = () => request('GET', '/reports')
export const getReport = (id) => request('GET', `/reports/${id}`)
export const updateReport = (id, body) => request('PATCH', `/reports/${id}`, body)
export const updatePursuit = (id, body) => request('PUT', `/reports/${id}/pursuit`, body)
export const deleteReport = (id) => request('DELETE', `/reports/${id}`)
// 이메일로 링크 받기 { to: 가린 주소 }. email은 게스트만
export const emailReport = (id, email, requestKey) => request('POST', `/reports/${id}/email`, { email }, { 'Idempotency-Key': requestKey })
export const openSharedReport = (token) => request('GET', '/shared-reports', undefined, { 'X-Report-Token': token })

// 챗봇, 피부과에서 물어볼 질문
export const getChat = (id) => request('GET', `/reports/${id}/chat`)
// requestKey: 같은 키로 다시 보내면 서버가 저장된 답을 주고 크레딧을 또 쓰지 않음
export const askChat = (id, question, requestKey) => request('POST', `/reports/${id}/chat`, { question }, { 'Idempotency-Key': requestKey })
export const makeQuestions = (id) => request('POST', `/reports/${id}/questions`)

// 크레딧과 충전(테스트 결제)
export const getCredit = () => request('GET', '/credits')
export const getLedger = (before) => request('GET', '/credits/ledger' + (before ? `?before=${before}` : ''))
export const getProducts = () => request('GET', '/payments/products')
export const createOrder = (productCode) => request('POST', '/payments/orders', { productCode })
export const getOrder = (orderId) => request('GET', `/payments/orders/${orderId}`)
export const confirmPayment = (body) => request('POST', '/payments/confirm', body)

// 내 GMS 키 { enabled, masked }. 키 전체는 서버가 다시 보내주지 않음
export const getGmsKey = () => request('GET', '/members/me/gms-key')
export const saveGmsKey = (key) => request('PUT', '/members/me/gms-key', { key })
export const deleteGmsKey = () => request('DELETE', '/members/me/gms-key')

// 시술 일정. month: '2026-12', 없으면 다가오는 일정
export const getSchedules = (month) => request('GET', '/schedules' + (month ? `?month=${month}` : ''))
export const createSchedule = (body) => request('POST', '/schedules', body)
export const updateSchedule = (id, body) => request('PUT', `/schedules/${id}`, body)
export const deleteSchedule = (id) => request('DELETE', `/schedules/${id}`)

// 수다방
export const getPosts = (params = {}) => request('GET', '/posts?' + new URLSearchParams(params))
export const getPost = (id) => request('GET', `/posts/${id}`)
export const createPost = (body) => request('POST', '/posts', body)
export const updatePost = (id, body) => request('PUT', `/posts/${id}`, body)
export const deletePost = (id) => request('DELETE', `/posts/${id}`)
export const createComment = (id, content) => request('POST', `/posts/${id}/comments`, { content })
export const deleteComment = (id, commentId) => request('DELETE', `/posts/${id}/comments/${commentId}`)
