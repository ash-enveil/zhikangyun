import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

/**
 * Vite 配置
 *
 * 为什么配 proxy 而不是让前端直接写 http://localhost:8080？
 * ① 浏览器会有跨域限制，虽然后端配了 CORS，但开发时用代理更省事
 * ② 部署到服务器时后端地址会变，配了代理前端代码一行都不用改
 *
 * Element Plus 按需引入：AutoImport 负责 ElMessage/ElMessageBox 等 JS 调用，
 * Components 负责模板里的 <el-xxx> 组件，两者共用 ElementPlusResolver，
 * 组件样式随用随加载，不再全量引入 element-plus/dist/index.css。
 *
 * 端口与后端地址优先读环境变量（由 scripts/start-all.sh 从 .env 导出）：
 *   FRONTEND_PORT   前端端口，默认 5173
 *   VITE_API_TARGET 后端地址，默认 http://localhost:8080
 */
const frontendPort = Number(process.env.FRONTEND_PORT) || 5173
const apiTarget = process.env.VITE_API_TARGET || `http://localhost:${Number(process.env.SERVER_PORT) || 8080}`

export default defineConfig({
  plugins: [
    vue(),
    AutoImport({
      resolvers: [ElementPlusResolver()]
    }),
    Components({
      resolvers: [ElementPlusResolver()]
    })
  ],
  server: {
    port: frontendPort,
    host: '0.0.0.0',
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist'
  }
})
