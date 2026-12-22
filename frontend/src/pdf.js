// 캔버스에 A4 리포트를 그린 뒤 PDF로 묶음. 외부 라이브러리와 서버를 쓰지 않음
import { dateTimeText } from './format'

const W = 1240, H = 1754, M = 96
const FONT = "'Pretendard Variable', Pretendard, 'Apple SD Gothic Neo', 'Noto Sans KR', sans-serif"
const TEXT = '#1C1F21', SUB = '#5F676C', PINK = '#C2255C'

// report: 리포트 상세, photos: [원본 캔버스, 편집본 캔버스] 또는 null
export async function reportPdf(report, photos) {
  await document.fonts?.ready
  const pages = []
  let ctx
  let y = 0

  const page = () => {
    const c = document.createElement('canvas')
    c.width = W
    c.height = H
    ctx = c.getContext('2d')
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, W, H)
    pages.push(c)
    y = M
  }
  const need = (h) => { if (y + h > H - M) page() }

  // 한 줄에 들어갈 만큼 잘라서 배열로
  const wrap = (s) => s.split('\n').flatMap((para) => {
    const lines = []
    let line = ''
    for (const word of para.split(' ')) {
      const next = line ? `${line} ${word}` : word
      if (ctx.measureText(next).width <= W - M * 2) { line = next; continue }
      if (line) lines.push(line)
      line = ''
      for (const ch of word) {
        if (ctx.measureText(line + ch).width > W - M * 2) { lines.push(line); line = '' }
        line += ch
      }
    }
    return [...lines, line]
  })
  const text = (s, size, weight, color, gap = 0) => {
    const font = `${weight} ${size}px ${FONT}`
    const height = size * 1.55
    ctx.font = font
    for (const line of wrap(s)) {
      need(height)
      ctx.font = font
      ctx.fillStyle = color
      ctx.textBaseline = 'top'
      ctx.fillText(line, M, y + size * 0.2)
      y += height
    }
    y += gap
  }
  const head = (s) => { need(340); y += 28; text(s, 32, 700, TEXT, 8) }

  page()
  text('역삼언니 상담 리포트', 26, 600, PINK)
  text(report.title, 46, 700, TEXT)
  text(`${dateTimeText(report.createdAt)} 작성`, 24, 400, SUB, 16)

  if (photos) {
    const s = (W - M * 2 - 24) / 2
    // 얼굴 주변만 (가로 70%, 세로 84%) 잘라서 넣음
    photos.forEach((c, i) => ctx.drawImage(c, c.width * 0.15, c.width * 0.06, c.width * 0.7, c.width * 0.84, M + i * (s + 24), y, s, s * 1.2))
    y += s * 1.2 + 12
    ctx.font = `500 24px ${FONT}`
    ctx.fillStyle = SUB
    ctx.fillText('원본', M, y)
    ctx.fillText('편집본 (시뮬레이션)', M + s + 24, y)
    y += 44
  }

  if (report.summary) { head('전체 요약'); text(report.summary, 26, 400, TEXT) }

  head('내 얼굴과 추구미')
  if (report.faceShape) text(`얼굴형: ${report.faceShape}`, 26, 400, TEXT)
  if (report.nowMood) text(`지금 분위기: ${report.nowMood}`, 26, 400, TEXT)
  if (report.pursuit.line) text(`추구미: ${report.pursuit.types.join(', ')}\n${report.pursuit.line}`, 26, 400, TEXT)
  text(`바꾼 곳: ${report.edits.map((e) => `${e.filterName} ${e.strength}`).join(', ')}`, 26, 400, TEXT)
  text('숫자는 사진을 바꾼 정도(0~10)예요. 시술량이나 결과를 뜻하지 않아요.', 22, 400, SUB)

  if (report.recommendations.length) {
    head('상담해볼 시술')
    for (const r of report.recommendations) {
      need(200)
      text(r.level ? `${r.name}  (${r.level})` : r.name, 28, 700, TEXT)
      if (r.reason) text(r.reason, 24, 400, TEXT)
      const facts = [r.cost && `비용 약 ${r.cost}${r.costBasis ? ` (${r.costBasis})` : ''}`, r.duration && `유지 ${r.duration}`, r.downtime && `회복 ${r.downtime}`]
      text(facts.filter(Boolean).join('\n'), 24, 400, SUB, 20)
    }
  }
  if (report.questions.length) {
    head('피부과에서 물어볼 질문')
    report.questions.forEach((q) => text(`□  ${q.question}`, 26, 400, TEXT, 6))
  }
  if (report.memo?.trim()) { head('메모'); text(report.memo.trim(), 26, 400, TEXT) }
  y += 24
  text(report.notice, 22, 400, SUB)

  const enc = new TextEncoder(), parts = [], offs = []
  let len = 0
  const put = (b) => { const u = typeof b === 'string' ? enc.encode(b) : b; parts.push(u); len += u.length }
  const obj = (id, body) => { offs[id] = len; put(`${id} 0 obj\n`); body(); put('\nendobj\n') }
  put('%PDF-1.4\n')
  obj(1, () => put('<</Type/Catalog/Pages 2 0 R>>'))
  obj(2, () => put(`<</Type/Pages/Count ${pages.length}/Kids[${pages.map((_, i) => `${3 + i * 3} 0 R`).join(' ')}]>>`))
  pages.forEach((c, i) => {
    const id = 3 + i * 3, jpg = Uint8Array.from(atob(c.toDataURL('image/jpeg', .9).split(',')[1]), x => x.charCodeAt(0))
    const draw = 'q 595 0 0 842 0 0 cm /I Do Q'
    obj(id, () => put(`<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Resources<</XObject<</I ${id + 1} 0 R>>>>/Contents ${id + 2} 0 R>>`))
    obj(id + 1, () => { put(`<</Type/XObject/Subtype/Image/Width ${W}/Height ${H}/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode/Length ${jpg.length}>>\nstream\n`); put(jpg); put('\nendstream') })
    obj(id + 2, () => put(`<</Length ${draw.length}>>\nstream\n${draw}\nendstream`))
  })
  const xref = len, count = 3 + pages.length * 3
  put(`xref\n0 ${count}\n0000000000 65535 f \n${offs.slice(1).map(o => `${String(o).padStart(10, '0')} 00000 n \n`).join('')}trailer\n<</Size ${count}/Root 1 0 R>>\nstartxref\n${xref}\n%%EOF`)
  return new Blob(parts, { type: 'application/pdf' })
}
