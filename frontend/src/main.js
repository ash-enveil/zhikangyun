import { createApp } from 'vue'
// 仅引入项目实际用到的图标，避免全量注册 @element-plus/icons-vue 的数百个图标
import {
  Aim,
  ArrowDown,
  Box,
  Calendar,
  ChatDotRound,
  ChatLineSquare,
  CircleCheck,
  Coin,
  Connection,
  Cpu,
  DataAnalysis,
  Document,
  DocumentChecked,
  EditPen,
  Expand,
  FirstAidKit,
  Fold,
  Grid,
  InfoFilled,
  List,
  Loading,
  Lock,
  MagicStick,
  Monitor,
  Odometer,
  Right,
  Sunny,
  Trophy,
  User,
  Warning
} from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import './assets/main.css'

const app = createApp(App)

// 模板里有 <component :is="'User'">、路由 meta.icon 这类「按字符串动态取图标」的写法，
// 必须全局注册对应图标组件，动态字符串才能解析成真正的图标。
const icons = {
  Aim,
  ArrowDown,
  Box,
  Calendar,
  ChatDotRound,
  ChatLineSquare,
  CircleCheck,
  Coin,
  Connection,
  Cpu,
  DataAnalysis,
  Document,
  DocumentChecked,
  EditPen,
  Expand,
  FirstAidKit,
  Fold,
  Grid,
  InfoFilled,
  List,
  Loading,
  Lock,
  MagicStick,
  Monitor,
  Odometer,
  Right,
  Sunny,
  Trophy,
  User,
  Warning
}
for (const [key, component] of Object.entries(icons)) {
  app.component(key, component)
}

app.use(router)
app.mount('#app')
