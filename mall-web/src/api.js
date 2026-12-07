export function money(value) {
  return Number(value || 0).toFixed(2)
}

export function toast(message) {
  window.dispatchEvent(new CustomEvent('yks-toast', { detail: message }))
}

export async function api(url, options = {}) {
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
  if (body.code === 401) {
    localStorage.removeItem('yks-mall-token')
    localStorage.removeItem('yks-mall-user')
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
