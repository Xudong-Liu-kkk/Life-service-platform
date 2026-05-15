import axios from 'axios'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

// 标记是否正在刷新 token
let refreshing = false
let refreshQueue = []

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

// 响应拦截器：处理 token 过期 → 自动刷新
request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code === 401) {
      return handle401(response.config)
    }
    if (res.code && res.code !== 200) {
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      return handle401(error.config)
    }
    return Promise.reject(error)
  }
)

async function handle401(failedConfig) {
  // 避免并发刷新
  if (refreshing) {
    return new Promise((resolve) => {
      refreshQueue.push((token) => {
        failedConfig.headers.Authorization = `Bearer ${token}`
        resolve(request(failedConfig))
      })
    })
  }

  refreshing = true
  const refreshToken = localStorage.getItem('refreshToken')

  if (!refreshToken) {
    refreshing = false
    clearAndRedirect()
    return Promise.reject(new Error('请登录'))
  }

  try {
    const expiredAccessToken = localStorage.getItem('accessToken')
    const res = await axios.post('/api/user/refresh', null, {
      headers: {
        'Content-Type': 'application/json',
        'Refresh-Token': refreshToken,
        ...(expiredAccessToken ? { Authorization: `Bearer ${expiredAccessToken}` } : {})
      }
    })

    if (res.data.code === 200) {
      const newToken = res.data.data.accessToken
      localStorage.setItem('accessToken', newToken)

      // 重放队列中的请求
      refreshQueue.forEach(cb => cb(newToken))
      refreshQueue = []

      // 重试原请求
      failedConfig.headers.Authorization = `Bearer ${newToken}`
      return request(failedConfig)
    }
  } catch (e) { /* refresh failed */ }
  finally { refreshing = false }

  clearAndRedirect()
  return Promise.reject(new Error('登录已过期'))
}

function clearAndRedirect() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('refreshToken')
  router.push('/login')
}

export default request
