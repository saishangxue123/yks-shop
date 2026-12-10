export function money(value) {
  return Number(value || 0).toFixed(2)
}

export function toast(message) {
  window.dispatchEvent(new CustomEvent('yks-toast', { detail: message }))
}

export function saveMallSession(data) {
  localStorage.setItem('yks-mall-token', data.accessToken)
  localStorage.setItem('yks-mall-refresh', data.refreshToken)
  localStorage.setItem('yks-mall-user', JSON.stringify(data.user))
  window.dispatchEvent(new Event('yks-user'))
}

export function clearMallSession() {
  localStorage.removeItem('yks-mall-token')
  localStorage.removeItem('yks-mall-refresh')
  localStorage.removeItem('yks-mall-user')
  window.dispatchEvent(new Event('yks-user'))
}

export function mallLoggedIn() {
  return Boolean(localStorage.getItem('yks-mall-token') || localStorage.getItem('yks-mall-refresh'))
}

let refreshing = null

function refreshAccess() {
  const refreshToken = localStorage.getItem('yks-mall-refresh')
  if (!refreshToken) return Promise.resolve(null)
  if (!refreshing) {
    refreshing = fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken, portal: 'mall' })
    })
      .then((response) => response.json())
      .then((body) => {
        if (!body || body.code !== 0) return null
        saveMallSession(body.data)
        return body.data.accessToken
      })
      .catch(() => null)
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

export async function api(url, options = {}, allowRefresh = true) {
  const token = localStorage.getItem('yks-mall-token')
  const response = await fetch('/api' + url, {
    method: options.method || 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: 'Bearer ' + token } : {})
    },
    body: options.body === undefined ? undefined : JSON.stringify(options.body)
  })
  const body = await response.json()
  if (body.code === 401 && allowRefresh && !url.startsWith('/auth/')) {
    const next = await refreshAccess()
    if (next) return api(url, options, false)
  }
  if (body.code === 401) {
    clearMallSession()
    const redirect = encodeURIComponent(location.pathname + location.search)
    if (!location.pathname.startsWith('/login')) location.href = '/login?redirect=' + redirect
    throw new Error(body.message)
  }
  if (body.code !== 0) {
    toast(body.message || '请求失败')
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

export function remainText(epoch, serverNow, fetchedAt) {
  const now = serverNow + (Date.now() - fetchedAt)
  let seconds = Math.max(0, Math.floor((epoch - now) / 1000))
  const days = Math.floor(seconds / 86400)
  seconds %= 86400
  const hours = Math.floor(seconds / 3600)
  seconds %= 3600
  const minutes = Math.floor(seconds / 60)
  const secs = seconds % 60
  const pad = (n) => String(n).padStart(2, '0')
  return days > 0 ? `${days}天 ${pad(hours)}:${pad(minutes)}:${pad(secs)}` : `${pad(hours)}:${pad(minutes)}:${pad(secs)}`
}
