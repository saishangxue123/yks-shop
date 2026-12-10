import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 20000 })

export function saveAdminSession(data) {
  localStorage.setItem('yks-admin-token', data.accessToken)
  localStorage.setItem('yks-admin-refresh', data.refreshToken)
  localStorage.setItem('yks-admin-user', JSON.stringify(data.user))
}

export function clearAdminSession() {
  localStorage.removeItem('yks-admin-token')
  localStorage.removeItem('yks-admin-refresh')
  localStorage.removeItem('yks-admin-user')
}

export function adminLoggedIn() {
  return Boolean(localStorage.getItem('yks-admin-token') || localStorage.getItem('yks-admin-refresh'))
}

let refreshing = null

function refreshAdmin() {
  const refreshToken = localStorage.getItem('yks-admin-refresh')
  if (!refreshToken) return Promise.resolve(null)
  if (!refreshing) {
    refreshing = axios.post('/api/auth/refresh', { refreshToken, portal: 'admin' })
      .then((res) => {
        const body = res.data
        if (!body || body.code !== 0) return null
        saveAdminSession(body.data)
        return body.data.accessToken
      })
      .catch(() => null)
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('yks-admin-token')
  if (token) config.headers.Authorization = 'Bearer ' + token
  return config
})

http.interceptors.response.use(
  async (res) => {
    const body = res.data
    if (body.code === 401) {
      const config = res.config
      if (!config._retry && !String(config.url || '').includes('/auth/')) {
        config._retry = true
        const token = await refreshAdmin()
        if (token) {
          config.headers.Authorization = 'Bearer ' + token
          return http(config)
        }
      }
      clearAdminSession()
      if (location.pathname !== '/login') location.href = '/login'
      return Promise.reject(new Error(body.message))
    }
    if (body.code !== 0) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body.data
  },
  () => {
    ElMessage.error('网络异常')
    return Promise.reject(new Error('网络异常'))
  }
)

export default http

export function money(value) {
  return Number(value || 0).toFixed(2)
}

export function shiftDays(days) {
  const date = new Date(Date.now() + days * 86400000)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}
