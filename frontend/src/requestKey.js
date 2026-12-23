// 요청 키(Idempotency-Key). randomUUID는 https나 localhost에서만 있음
export const newKey = () => crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
