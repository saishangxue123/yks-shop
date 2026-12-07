<template>
  <main class="page" v-if="order">
    <h1>{{ order.statusText }}</h1>
    <p class="muted">{{ order.orderNo }} · {{ order.createdAt }}</p>
    <article v-for="line in order.lines" :key="line.skuId" class="order">
      <div>
        <strong>{{ line.productName }}</strong>
        <div class="muted">{{ line.spec }} × {{ line.quantity }} <template v-if="line.directName">· {{ line.directName }}</template></div>
      </div>
      <div>¥{{ money(line.lineAmount) }}</div>
    </article>
    <p>商品金额 ¥{{ money(order.goodsAmount) }}</p>
    <p>运费 ¥{{ money(order.freightAmount) }}</p>
    <p>优惠券 {{ order.couponTitle || '未使用' }} -¥{{ money(order.couponDiscount) }}</p>
    <p class="price">应付 ¥{{ money(order.payAmount) }}</p>
    <p>{{ order.receiverName }} {{ order.receiverPhone }}</p>
    <p>{{ order.address }}</p>
    <div class="actions">
      <button v-if="order.status === 'PENDING_PAY'" class="btn" @click="pay">模拟支付</button>
      <button v-if="order.status === 'PENDING_PAY'" class="ghost" @click="cancel">取消订单</button>
      <button v-if="order.status === 'SHIPPED'" class="btn" @click="confirm">确认收货</button>
    </div>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, money, toast } from '../api'

const route = useRoute()
const order = ref(null)
async function load() {
  order.value = await api('/mall/orders/' + route.params.orderNo)
}
async function pay() {
  await api('/mall/orders/' + order.value.orderNo + '/pay', { method: 'POST' })
  toast('支付成功')
  load()
}
async function cancel() {
  await api('/mall/orders/' + order.value.orderNo + '/cancel', { method: 'POST' })
  load()
}
async function confirm() {
  await api('/mall/orders/' + order.value.orderNo + '/confirm', { method: 'POST' })
  load()
}
onMounted(load)
</script>
