import { createRouter, createWebHashHistory } from 'vue-router'
import { session } from './api'
import { shortMessage } from './credit'
import { setImage } from './design'
import { seenGuide } from './guide'
import { checkLogin, joinMessage, member } from './member'
import CalendarView from './views/CalendarView.vue'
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
import ReportView from './views/ReportView.vue'
import ResultView from './views/ResultView.vue'
import SharedReportView from './views/SharedReportView.vue'
import SignupView from './views/SignupView.vue'

const router = createRouter({
  // 주소가 /#/login 형태. Spring static에 넣어도 추가 설정 없이 새로고침이 됨
  history: createWebHashHistory(),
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

    // 디자인 → 리포트 만들기 → 리포트 → 챗봇
    { path: '/guide', component: GuideView },
    { path: '/design', component: DesignView, beforeEnter: () => seenGuide() || '/guide' }, // 처음이면 설명부터
    { path: '/result', component: ResultView },
    { path: '/reports/:id(\\d+)', component: ReportView, props: true },
    { path: '/reports/:id(\\d+)/chat', component: ChatView, props: true },
    { path: '/r/:token', component: SharedReportView, props: true, meta: { open: true } }, // 메일로 받은 24시간 링크 (로그인 없이)

    // 수다방
    { path: '/posts', component: PostsView },
    { path: '/posts/new', component: PostEditView, meta: { memberOnly: true } },
    { path: '/posts/:id(\\d+)', component: PostView, props: true },
    { path: '/posts/:id(\\d+)/edit', component: PostEditView, props: true, meta: { memberOnly: true } },

    { path: '/:any(.*)*', redirect: '/' },
  ],
})

// guest 화면(오프닝, 로그인, 회원가입)이 아니면 로그인이 필요함
router.beforeEach(async (to, from) => {
  await checkLogin()
  if (to.meta.open) return
  if (!to.meta.guest && !member.value) return '/opening'
  // 둘러보기 중에는 가입·로그인 화면에 갈 수 있음
  if (to.meta.guest && member.value && (!member.value.guest || to.path === '/opening')) return '/'
  if (to.meta.memberOnly && member.value.guest) {
    joinMessage.value = '수다방 글과 댓글은 가입하면 쓸 수 있어요.'
    return from.matched.length ? false : '/posts'
  }
})

// path: 탈퇴한 뒤에는 '/opening'
export function goLogin(path = '/login') {
  member.value = null
  setImage(null) // 다음 사람에게 내 사진이 보이지 않게
  router.push(path)
}
session.onExpired = () => goLogin()
session.onJoinNeeded = (message) => { joinMessage.value = message }
// 게스트는 충전할 수 없어서 가입을 안내
session.onCreditShort = (message) => {
  if (member.value?.guest) joinMessage.value = message + ' 가입하면 크레딧을 더 드려요.'
  else shortMessage.value = message
}

export default router
