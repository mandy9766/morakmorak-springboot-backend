import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import { router } from './router'
import './assets/colors_and_type.css'
import './assets/auth.css'
import './assets/main.css'
import './assets/detail.css'
import './assets/flows.css'
import './assets/write.css'
import './assets/admin.css'
import './assets/notify.css'
import './assets/mypage.css'
import './assets/chat.css'
import './style.css'

createApp(App)
  .use(createPinia())
  .use(router)
  .mount('#app')
