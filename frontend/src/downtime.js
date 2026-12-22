// 시술의 회복 문구(downtime_text)를 달력에 쓸 수 있게 풀어줌
// 예: '붓기·멍 2~7일' → { symptoms: ['붓기', '멍'], days: 7 }
// 문구는 data.sql(노션 매핑표) 기준. 형식이 바뀌면 여기 규칙도 같이 바꿔야 함

const SYMPTOMS = ['통증', '붓기', '멍', '엠보', '붉음', '팽진', '딱지', '뻐근함']
const SOMEDAYS = 3 // '며칠'은 3일로 봄

export function parseDowntime(text) {
  if (!text) return { symptoms: [], days: 0 }
  text = text.replace(/효과는[^,.]*/g, '') // '효과는 3~7일 뒤'는 회복 기간이 아님
  const symptoms = SYMPTOMS.filter((s) => text.includes(s)).sort((a, b) => text.indexOf(a) - text.indexOf(b))
  const nums = [...text.matchAll(/(\d+)\s*(?:~\s*(\d+))?\s*일/g)].map((m) => Number(m[2] ?? m[1]))
  let days = nums.length ? Math.max(...nums) : 0
  if (!days && text.includes('하루')) days = 1
  if (!days && text.includes('며칠')) days = SOMEDAYS
  return { symptoms, days }
}

// 회복 기간의 앞 60%는 진하게, 나머지는 연하게. 시술 날이 1일째
export function downtimeSplit(days) {
  const strong = days ? Math.max(1, Math.round(days * 0.6)) : 0
  return { strong, light: days - strong }
}

// { '2026-12-22': 'strong' | 'light' } 겹치면 진한 쪽
export function downtimeDays(schedules, dayKey) {
  const marks = {}
  for (const s of schedules) {
    const { days } = parseDowntime(s.downtimeText)
    if (!days) continue
    const { strong } = downtimeSplit(days)
    const start = new Date(s.scheduledAt.slice(0, 10) + 'T00:00:00')
    for (let i = 0; i < days; i++) {
      const key = dayKey(new Date(start.getFullYear(), start.getMonth(), start.getDate() + i))
      const level = i < strong ? 'strong' : 'light'
      if (marks[key] !== 'strong') marks[key] = level
    }
  }
  return marks
}
