<template>
  <main class="page">
    <section class="hero">
      <h1>先看价格，再看规则。</h1>
      <p>雾白杯子正在直降，买满三只可以叠满减券。托特包每人限购两件。石膏摆件还没开售，可以先放进购物车。</p>
    </section>
    <div class="filters">
      <button class="chip" :class="{ on: !categoryId }" @click="pick(null)">全部</button>
      <button v-for="item in categories" :key="item.id" class="chip" :class="{ on: categoryId === item.id }" @click="pick(item.id)">{{ item.name }}</button>
      <input v-model="keyword" class="search" placeholder="搜索商品" @keyup.enter="load" />
    </div>
    <section class="grid">
      <router-link v-for="item in products" :key="item.productId" class="card" :to="'/product/' + item.productId">
        <div class="cover" :style="{ background: item.coverTone }">{{ item.coverLabel }}</div>
        <div class="body">
          <div class="tags"><span v-for="tag in item.tags" :key="tag" class="tag">{{ tag }}</span></div>
          <h3>{{ item.name }}</h3>
          <div class="price">
            ¥{{ money(item.discountPrice || item.price) }}
            <s v-if="item.discountPrice">¥{{ money(item.price) }}</s>
          </div>
          <div v-if="item.soldOut" class="muted">已售罄</div>
          <div v-else-if="item.salePhase === 'PENDING'" class="muted">未开售 {{ countdown(item) }}</div>
          <div v-else-if="item.salePhase === 'STARTED'" class="muted">已开售</div>
        </div>
      </router-link>
    </section>
  </main>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { api, money, remainText } from '../api'

const categories = ref([])
const products = ref([])
const categoryId = ref(null)
const keyword = ref('')
const serverNow = ref(Date.now())
const fetchedAt = ref(Date.now())
const tick = ref(0)
let timer

async function load() {
  const params = new URLSearchParams()
  if (categoryId.value) params.set('categoryId', categoryId.value)
  if (keyword.value) params.set('keyword', keyword.value)
  const data = await api('/mall/home' + (params.toString() ? '?' + params.toString() : ''))
  categories.value = data.categories
  products.value = data.products
  serverNow.value = data.serverNow
  fetchedAt.value = Date.now()
}
function pick(id) {
  categoryId.value = id
  load()
}
function countdown(item) {
  tick.value
  if (!item.saleStartEpoch) return ''
  return remainText(item.saleStartEpoch, serverNow.value, fetchedAt.value)
}
onMounted(() => {
  load()
  timer = setInterval(() => { tick.value++ }, 1000)
})
onUnmounted(() => clearInterval(timer))
</script>
