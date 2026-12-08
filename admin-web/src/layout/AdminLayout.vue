<template>
  <div class="layout">
    <aside class="sider">
      <div class="logo"><i></i> YKS 运营平台</div>
      <el-menu
        router
        :default-active="route.path"
        background-color="#001529"
        text-color="rgba(255,255,255,0.65)"
        active-text-color="#fff"
      >
        <el-menu-item index="/dashboard">概览</el-menu-item>
        <el-sub-menu index="goods">
          <template #title>商品管理</template>
          <el-menu-item index="/category">类目</el-menu-item>
          <el-menu-item index="/product">商品列表</el-menu-item>
          <el-menu-item index="/stock-log">库存明细</el-menu-item>
          <el-menu-item index="/freight">运费模板</el-menu-item>
        </el-sub-menu>
        <el-sub-menu index="order">
          <template #title>订单管理</template>
          <el-menu-item index="/order">订单列表</el-menu-item>
        </el-sub-menu>
        <el-sub-menu index="marketing">
          <template #title>营销工具</template>
          <el-menu-item index="/coupon">优惠券管理</el-menu-item>
          <el-menu-item index="/coupon-issue">发券管理</el-menu-item>
          <el-menu-item index="/promotion">单品直降</el-menu-item>
          <el-menu-item index="/purchase-limit">限购</el-menu-item>
          <el-menu-item index="/timed-sale">限时开售</el-menu-item>
        </el-sub-menu>
      </el-menu>
    </aside>
    <section class="main">
      <header class="navbar">
        <strong>{{ route.meta.title || '运营平台' }}</strong>
        <div>
          <span class="muted">{{ user?.nickname }}</span>
          <el-button link type="primary" @click="logout">退出</el-button>
        </div>
      </header>
      <div class="content">
        <router-view />
      </div>
    </section>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
import http from '../api'

const route = useRoute()
const router = useRouter()
const user = JSON.parse(localStorage.getItem('yks-admin-user') || 'null')

async function logout() {
  await http.post('/auth/logout').catch(() => {})
  localStorage.removeItem('yks-admin-token')
  localStorage.removeItem('yks-admin-user')
  router.push('/login')
}
</script>
