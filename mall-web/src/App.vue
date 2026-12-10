<template>
  <div>
    <header v-if="showNav" class="nav">
      <router-link class="brand" to="/"><span>集</span> YKS 市集</router-link>
      <nav>
        <router-link to="/">首页</router-link>
        <router-link to="/agent">导购</router-link>
        <router-link to="/cart">购物车</router-link>
        <router-link to="/orders">订单</router-link>
        <router-link to="/coupons">优惠券</router-link>
      </nav>
      <button v-if="user" class="text" @click="logout">{{ user.nickname }} · 退出</button>
      <router-link v-else to="/login">登录</router-link>
    </header>
    <router-view />
    <div v-if="message" class="toast">{{ message }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, clearMallSession } from './api'

const route = useRoute()
const router = useRouter()
const message = ref('')
const user = ref(JSON.parse(localStorage.getItem('yks-mall-user') || 'null'))
const showNav = computed(() => route.path !== '/login')
let timer

function onToast(event) {
  message.value = event.detail
  clearTimeout(timer)
  timer = setTimeout(() => { message.value = '' }, 2400)
}
function onUser() {
  user.value = JSON.parse(localStorage.getItem('yks-mall-user') || 'null')
}
async function logout() {
  try {
    await api('/auth/logout', { method: 'POST' })
  } catch {
    /* 令牌已经失效时，本地仍然清掉 */
  }
  clearMallSession()
  user.value = null
  router.push('/login')
}
onMounted(() => {
  window.addEventListener('yks-toast', onToast)
  window.addEventListener('yks-user', onUser)
})
onUnmounted(() => {
  window.removeEventListener('yks-toast', onToast)
  window.removeEventListener('yks-user', onUser)
})
</script>
