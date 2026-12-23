// 최종 리포트 받기: 상담 질문을 정리한 뒤 PDF로 저장
import { makeQuestions } from './api'
import { edited, face, image, reportId } from './design'
import { drawPhoto } from './face/draw'
import { reportPdf } from './pdf'

// 질문 정리에 실패해도 리포트는 받을 수 있게 하고, 실패했다는 문구를 돌려줌
export async function downloadReport(report) {
  let questions = report.questions
  let failed = ''
  try {
    questions = await makeQuestions(report.id)
  } catch (e) {
    failed = e.code === 'AI_DAILY_LIMIT' ? '오늘은 질문을 더 정리할 수 없어서 이전 내용으로 저장했어요.'
      : '질문을 정리하지 못해서 질문 없이 저장했어요. 잠시 후 다시 받아보세요.'
  }

  // 사진은 저장하지 않으므로, 방금 디자인한 리포트일 때만 들어감
  const photos = report.id === reportId.value && edited.value
    ? [image.value, edited.value].map((img) => {
        const canvas = document.createElement('canvas')
        canvas.width = 720
        canvas.height = 960
        drawPhoto(canvas, img, face.value.crop)
        return canvas
      })
    : null

  const link = document.createElement('a')
  link.href = URL.createObjectURL(await reportPdf({ ...report, questions }, photos))
  link.download = `역삼언니 ${report.title.replace(/[\\/:*?"<>|]/g, ' ')}.pdf`
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 60000)

  return { questions, message: failed || 'PDF로 저장했어요.' }
}
