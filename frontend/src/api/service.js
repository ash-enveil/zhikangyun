import axios from 'axios'
import router from '../router'

/**
 * 统一的 HTTP 封装（课程 10-22 讲的 service.js）
 *
 * 为什么要封装而不在每个页面直接 axios.get？
 *  ① Token 只在这里读一次，不用每个接口手动传
 *  ② 401 只在这里处理一次，不用每页写跳转
 *  ③ 后端统一返回 {code,message,success,tag}，在这里剥掉外壳，
 *     页面里拿到的就是纯粹的 tag 业务数据，写起来干净
 */

const service = axios.create({
  baseURL: '',
  timeout: 60000 // AI 生成可能十几秒，超时要给足
})

// ============ 请求拦截器 ============
service.interceptors.request.use(
  (config) => {
    // 课程 10-23 强调过：localStorage 的键名必须是 token
    const token = localStorage.getItem('token')
    if (token) {
      // 注意：不加 Bearer 前缀，后端拦截器就是这么取的
      config.headers['Authorization'] = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// ============ 响应拦截器 ============
service.interceptors.response.use(
  (response) => {
    const res = response.data

    // 后端固定四字段，success 为 true 才算成功
    if (res.success) {
      return res
    }

    // 401：登录过期，清 Token 回登录页
    if (res.code === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      ElMessage.warning(res.message || '登录已过期，请重新登录')
      router.push('/login')
      return Promise.reject(new Error(res.message || '未登录'))
    }

    // 其他业务错误
    ElMessage.error(res.message || '操作失败')
    return Promise.reject(new Error(res.message || '操作失败'))
  },
  (error) => {
    // 网络层面的错误（后端没启动、跨域失败等）
    if (error.code === 'ECONNABORTED' || error.message?.includes('timeout')) {
      ElMessage.error('请求超时，请稍后重试')
    } else if (error.response) {
      ElMessage.error(`服务异常（${error.response.status}），请检查后端是否启动`)
    } else {
      ElMessage.error('无法连接服务器，请确认后端已在 8080 端口启动')
    }
    return Promise.reject(error)
  }
)

export default service
