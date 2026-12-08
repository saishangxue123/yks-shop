<template>
  <main class="page coupon-grid">
    <section>
      <h1>我的优惠券</h1>
      <article v-for="item in mine" :key="item.instanceId" class="ticket">
        <b>{{ item.statusText }}</b>
        <div>
          <strong>{{ item.name }}</strong>
          <div>{{ item.description }}</div>
          <div class="muted">有效期至 {{ item.endTime }}</div>
        </div>
      </article>
      <p v-if="!mine.length" class="muted">还没有券。demo 账号启动时已经有一张满 199 减 30。</p>
    </section>
    <section>
      <h2>可领取</h2>
      <article v-for="item in claimable" :key="item.templateId" class="ticket">
        <b>领</b>
        <div>
          <strong>{{ item.name }}</strong>
          <div>{{ item.promotionText }} · {{ item.description }}</div>
          <button class="btn" @click="claim(item)">领取</button>
        </div>
      </article>
      <p v-if="!claimable.length" class="muted">暂时没有可领的券。</p>
    </section>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { api, toast } from '../api'

const mine = ref([])
const claimable = ref([])
async function load() {
  mine.value = await api('/mall/coupons')
  claimable.value = await api('/mall/coupons/claimable')
}
async function claim(item) {
  await api('/mall/coupons/' + item.templateId + '/claim', { method: 'POST' })
  toast('领取成功')
  load()
}
onMounted(load)
</script>
