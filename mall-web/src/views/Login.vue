<template>
  <main class="page login box">
    <h1>登录市集</h1>
    <div class="choices">
      <button type="button" class="choice" :class="{ on: mode === 'password' }" @click="mode = 'password'">密码登录</button>
      <button type="button" class="choice" :class="{ on: mode === 'sms' }" @click="mode = 'sms'">验证码登录</button>
    </div>

    <template v-if="mode === 'password'">
      <label>账号<input v-model="username" autocomplete="username" /></label>
      <label>密码<input v-model="password" type="password" autocomplete="current-password" @keyup.enter="submitPassword" /></label>
      <button class="btn" type="button" @click="submitPassword">登录</button>
      <p class="muted">买家 demo / demo123，另一个买家 buyer / buyer123。运营账号请去运营平台。</p>
    </template>

    <template v-else>
      <label>手机号<input v-model="phone" maxlength="11" inputmode="numeric" placeholder="11 位手机号" /></label>
      <label>验证码
        <span class="sms-row">
          <input v-model="smsCode" maxlength="6" inputmode="numeric" @keyup.enter="submitSms" />
          <button class="ghost" type="button" :disabled="cooldown > 0 || sending" @click="sendCode">
            {{ cooldown > 0 ? cooldown + ' 秒后重试' : '获取验证码' }}
          </button>
        </span>
      </label>
      <p v-if="mockCode" class="notice">演示环境不会发短信。验证码 {{ mockCode }}，5 分钟内有效。</p>
      <button class="btn" type="button" @click="submitSms">登录</button>
      <p class="muted">演示手机号 13800138001、13800138002。新号码第一次验证通过会自动注册为买家。</p>
    </template>
  </main>
</template>

<script setup>
import { onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, saveMallSession } from '../api'

const route = useRoute()
const router = useRouter()
const mode = ref('password')
const username = ref('demo')
const password = ref('demo123')
const phone = ref('13800138001')
const smsCode = ref('')
const mockCode = ref('')
const cooldown = ref(0)
const sending = ref(false)
let timer

function enter(data) {
  saveMallSession(data)
  router.replace(route.query.redirect || '/')
}

async function submitPassword() {
  try {
    enter(await api('/auth/login', {
      method: 'POST',
      body: { username: username.value, password: password.value, portal: 'mall' }
    }))
  } catch {
    /* 失败提示由请求层弹出 */
  }
}

async function sendCode() {
  sending.value = true
  try {
    const data = await api('/auth/sms/send', { method: 'POST', body: { phone: phone.value } })
    mockCode.value = data.code
    startCooldown(60)
  } catch {
    /* 失败提示由请求层弹出 */
  } finally {
    sending.value = false
  }
}

async function submitSms() {
  try {
    enter(await api('/auth/sms/login', {
      method: 'POST',
      body: { phone: phone.value, code: smsCode.value }
    }))
  } catch {
    /* 失败提示由请求层弹出 */
  }
}

function startCooldown(seconds) {
  cooldown.value = seconds
  clearInterval(timer)
  timer = setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0) clearInterval(timer)
  }, 1000)
}

onUnmounted(() => clearInterval(timer))
</script>
