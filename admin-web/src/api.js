import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 20000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('yks-admin-token')
  if (token) config.headers.Authorization = 'Bearer ' + token
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body.code === 401) {
      localStorage.removeItem('yks-admin-token')
      localStorage.removeItem('yks-admin-user')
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
