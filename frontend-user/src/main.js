import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
// Vant 基础样式
import 'vant/lib/index.css'
// 函数式组件样式（unplugin-vue-components 不会自动加载这些）
import 'vant/es/toast/index.css'
import 'vant/es/dialog/index.css'
import 'vant/es/notify/index.css'
import 'vant/es/image-preview/index.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)

app.mount('#app')
