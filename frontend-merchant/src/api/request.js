import axios from 'axios'
import router from '../router'

// 创建 Axios 实例
const request = axios.create({
  baseURL: '/api',      // Vite 代理转发到后端
  timeout: 10000,
})

// 请求拦截器：自动携带 access_token
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：处理 token 过期
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 后端返回 401 → token 过期
    if (res.code === 401) {
      localStorage.removeItem('accessToken')
      localStorage.removeItem('refreshToken')
      router.push('/login')
      return Promise.reject(new Error(res.message))
    }
    return res
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('accessToken')
      localStorage.removeItem('refreshToken')
      router.push('/login')
    }
    return Promise.reject(error)
  }
)

export default request
