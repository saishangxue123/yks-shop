<template>
  <div class="login-page">
    <aside class="login-side">
      <h1>运营平台</h1>
      <p>商品、订单和营销工具放在同一侧栏。菜单顺序对照 website-admin：商品管理、订单管理、营销工具。</p>
    </aside>
    <div class="login-card panel">
      <h2>登录</h2>
      <el-form :model="form" @submit.prevent="submit">
        <el-form-item label="账号">
          <el-input v-model="form.username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" style="width: 100%" :loading="loading" @click="submit">进入运营平台</el-button>
      </el-form>
      <p class="muted">演示账号 admin / admin123</p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'admin', password: 'admin123' })

async function submit() {
  loading.value = true
  try {
    const data = await http.post('/auth/login', { ...form, portal: 'admin' })
    localStorage.setItem('yks-admin-token', data.token)
    localStorage.setItem('yks-admin-user', JSON.stringify(data.user))
    router.push('/dashboard')
  } catch (error) {
    if (error.message) ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}
</script>
