<template>
  <main class="page">
    <h1>我的订单</h1>
    <article v-for="item in list" :key="item.orderNo" class="order">
      <div>
        <router-link :to="'/orders/' + item.orderNo"><strong>{{ item.orderNo }}</strong></router-link>
        <div class="muted">{{ item.createdAt }} · {{ item.statusText }}</div>
      </div>
      <div>
        <b class="price">¥{{ money(item.payAmount) }}</b>
        <div class="actions">
          <button v-if="item.status === 'PENDING_PAY'" class="btn" @click="pay(item)">支付</button>
          <button v-if="item.status === 'PENDING_PAY'" class="ghost" @click="cancel(item)">取消</button>
          <button v-if="item.status === 'SHIPPED'" class="btn" @click="confirm(item)">确认收货</button>
        </div>
      </div>
    </article>
    <p v-if="!list.length" class="muted">还没有订单。</p>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { api, money, toast } from '../api'

const list = ref([])
async function load() {
  const data = await api('/mall/orders')
  list.value = data.list
}
async function pay(item) {
  await api('/mall/orders/' + item.orderNo + '/pay', { method: 'POST' })
  toast('支付成功')
  load()
}
async function cancel(item) {
  await api('/mall/orders/' + item.orderNo + '/cancel', { method: 'POST' })
  load()
}
async function confirm(item) {
  await api('/mall/orders/' + item.orderNo + '/confirm', { method: 'POST' })
  load()
}
onMounted(load)
</script>
