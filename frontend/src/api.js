// 백엔드 호출은 모두 여기를 거침
async function request(method, url, body) {
  let res
  try {
    res = await fetch('/api' + url, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new Error('서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.')
  }

  // 로그아웃(204)처럼 내용이 없는 응답도 있음
  const data = await res.json().catch(() => null)

  if (!res.ok) {
    // 백엔드 ErrorResponse: { code, message }
    const error = new Error(data?.message ?? '서버에 연결하지 못했어요. 잠시 후 다시 시도해주세요.')
    error.status = res.status
    throw error
  }
  return data
}

export const signup = (form) => request('POST', '/members/signup', form)
export const login = (form) => request('POST', '/members/login', form)
export const logout = () => request('POST', '/members/logout')
export const getMe = () => request('GET', '/members/me')
export const getReports = () => request('GET', '/reports')
