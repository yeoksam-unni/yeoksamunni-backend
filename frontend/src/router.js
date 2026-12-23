import { createRouter } from 'vue-router'
import { session } from './api'
import { allowLeave, appHistory, leaveAuth, setupBack } from './back'
import { shortMessage } from './credit'
import { setImage } from './design'
import { seenGuide } from './guide'
import { checkLogin, joinMessage, member } from './member'
import { hideToast, toast } from './toast'
import CalendarView from './views/CalendarView.vue'
import ChatTabView from './views/ChatTabView.vue'
import ChatView from './views/ChatView.vue'
import CreditView from './views/CreditView.vue'
import DesignView from './views/DesignView.vue'
import FortuneView from './views/FortuneView.vue'
import GuideView from './views/GuideView.vue'
import HomeView from './views/HomeView.vue'
import LoginView from './views/LoginView.vue'
import MyView from './views/MyView.vue'
import OpeningView from './views/OpeningView.vue'
import PasswordView from './views/PasswordView.vue'
import PayResultView from './views/PayResultView.vue'
import PostEditView from './views/PostEditView.vue'
import PostsView from './views/PostsView.vue'
import PostView from './views/PostView.vue'
import QuestionsView from './views/QuestionsView.vue'
import ReportView from './views/ReportView.vue'
import ResultView from './views/ResultView.vue'
import SharedReportView from './views/SharedReportView.vue'
import SignupView from './views/SignupView.vue'

const router = createRouter({
  history: appHistory,
  routes: [
    { path: '/opening', component: OpeningView, meta: { guest: true } },
    { path: '/login', component: LoginView, meta: { guest: true } },
    { path: '/signup', component: SignupView, meta: { guest: true } },
    { path: '/password', component: PasswordView, meta: { guest: true } },

    { path: '/', component: HomeView },
    { path: '/my', component: MyView },
    { path: '/credits', component: CreditView },
    { path: '/pay', component: PayResultView, meta: { open: true } }, // 결제창에서 돌아온 곳 (로그인이 없을 수 있음)
    { path: '/calendar', component: CalendarView },
    { path: '/fortune', component: FortuneView },
    { path: '/chat', component: ChatTabView }, // 하단 메뉴의 AI 챗봇

    // 디자인 → 리포트 만들기 → 리포트 → 챗봇
    { path: '/guide', component: GuideView },
    { path: '/design', component: DesignView, beforeEnter: () => seenGuide() || '/guide' }, // 처음이면 설명부터
    { path: '/result', component: ResultView },
    { path: '/reports/:id(\\d+)', component: ReportView, props: true },
    { path: '/reports/:id(\\d+)/chat', component: ChatView, props: true },
    { path: '/r/:token', component: SharedReportView, props: true, meta: { open: true } }, // 메일로 받은 24시간 링크 (로그인 없이)

    // 수다방, 발표 질문함
    { path: '/questions', component: QuestionsView },
    { path: '/posts', component: PostsView },
    { path: '/posts/new', component: PostEditView, meta: { memberOnly: true } },
    { path: '/posts/:id(\\d+)', component: PostView, props: true },
    { path: '/posts/:id(\\d+)/edit', component: PostEditView, props: true, meta: { memberOnly: true } },

    { path: '/:any(.*)*', redirect: '/' },
  ],
})

setupBack(router)

// guest 화면(오프닝, 로그인, 회원가입)이 아니면 로그인이 필요함
router.beforeEach(async (to, from) => {
  await checkLogin()
  if (to.meta.open) return
  if (!to.meta.guest && !member.value) {
    if (!from.matched.length && to.path !== '/') wanted = { path: to.fullPath } // 로그인하면 열려던 화면으로
    return { path: '/opening', replace: true }
  }
  // 둘러보기 중에는 가입·로그인 화면에 갈 수 있음
  if (to.meta.guest && member.value && (!member.value.guest || to.path === '/opening')) return '/'
  if (to.meta.memberOnly && member.value.guest) {
    joinMessage.value = '수다방 글과 댓글은 가입하면 쓸 수 있어요.'
    return from.matched.length ? false : '/posts'
  }
})

// 로그인이 풀려서 멈춘 화면 { path, id }. 같은 사람이 다시 로그인하면 여기로 돌아감
let wanted = null

// path: 탈퇴한 뒤에는 '/opening'
export async function goLogin(path = '/login') {
  member.value = wanted = null
  setImage(null) // 다음 사람에게 내 사진이 보이지 않게
  await leave(path)
}
async function leave(path) {
  allowLeave(true) // 이미 로그아웃된 뒤라 저장하지 않은 내용을 다시 묻지 않음
  try { await router.replace(path) } finally { allowLeave(false) }
}

session.onExpired = () => {
  if (!member.value) return // 여러 요청이 한꺼번에 끝난 경우 한 번만
  const { id, guest } = member.value
  wanted = { path: router.currentRoute.value.fullPath, id }
  member.value = null
  toast(guest ? '둘러보기 24시간이 지나 기록이 지워졌어요. 다시 시작하거나 가입해 주세요.'
    : '로그인 시간이 끝났어요. 다시 로그인하면 보던 화면으로 돌아가요.', 'error')
  leave('/login')
}

// 로그인·가입·둘러보기를 마쳤을 때. 뒤로가기를 눌러도 로그인 화면이 다시 나오지 않음
export async function enter(me, kind) {
  const same = wanted && (wanted.id === me.id || (!wanted.id && kind === 'login'))
  if (wanted?.id && !same) setImage(null) // 다른 사람이 들어왔으면 앞사람의 사진을 지움
  const next = same ? wanted.path : null
  wanted = null
  hideToast()
  await leaveAuth(router, next, () => { member.value = me })
}
session.onJoinNeeded = (message) => { joinMessage.value = message }
// 게스트는 충전할 수 없어서 가입을 안내
session.onCreditShort = (message) => {
  if (member.value?.guest) joinMessage.value = message + ' 가입하면 크레딧을 더 드려요.'
  else shortMessage.value = message
}

export default router
