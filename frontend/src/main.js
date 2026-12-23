import './paymentReturn' // 라우터보다 먼저
import './theme'
import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './style.css'

createApp(App).use(router).mount('#app')
