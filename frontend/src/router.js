import { createRouter, createWebHashHistory } from 'vue-router'
import { checkLogin, member } from './member'
import HomeView from './views/HomeView.vue'
import LoginView from './views/LoginView.vue'
import SignupView from './views/SignupView.vue'

const router = createRouter({
  // 주소가 /#/login 형태. Spring static에 넣어도 추가 설정 없이 새로고침이 됨
  history: createWebHashHistory(),
  routes: [
    { path: '/', component: HomeView, meta: { needLogin: true } },
    { path: '/login', component: LoginView },
    { path: '/signup', component: SignupView },
    { path: '/:any(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  await checkLogin()
  if (to.meta.needLogin && !member.value) return '/login'
  if (!to.meta.needLogin && member.value) return '/'
})

export default router
