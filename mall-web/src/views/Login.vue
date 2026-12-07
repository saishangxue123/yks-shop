<template>
  <main class="page login box">
    <h1>登录市集</h1>
    <label>账号<input v-model="username" /></label>
    <label>密码<input v-model="password" type="password" @keyup.enter="submit" /></label>
    <button class="btn" @click="submit">登录</button>
    <p class="muted">买家 demo / demo123，另一个买家 buyer / buyer123。运营账号请去运营平台。</p>
  </main>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const username = ref('demo')
const password = ref('demo123')

async function submit() {
  const data = await api('/auth/login', { method: 'POST', body: { username: username.value, password: password.value, portal: 'mall' } })
  localStorage.setItem('yks-mall-token', data.token)
  localStorage.setItem('yks-mall-user', JSON.stringify(data.user))
  window.dispatchEvent(new Event('yks-user'))
  router.replace(route.query.redirect || '/')
}
</script>
