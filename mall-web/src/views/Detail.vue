<template>
  <main v-if="product" class="page detail">
    <div class="cover" :style="{ background: product.coverTone }">{{ product.coverLabel }}</div>
    <section>
      <div class="tags"><span v-for="tag in product.tags" :key="tag" class="tag">{{ tag }}</span></div>
      <h1>{{ product.name }}</h1>
      <p class="muted">{{ product.categoryName }} · {{ product.shippingText }} · {{ product.freightText }}</p>
      <p class="price" v-if="current">
        ¥{{ money(current.discountPrice) }}
        <s v-if="current.directName">¥{{ money(current.price) }}</s>
      </p>
      <p v-if="current?.directName" class="muted">{{ current.directName }}</p>
      <p v-if="current?.pendingSale" class="notice">距离开售 {{ countdown }}，现在可以加入购物车，还不能下单。</p>
      <p v-else-if="current?.block" class="notice">{{ current.block }}</p>
      <h3>规格</h3>
      <div class="choices">
        <button v-for="sku in product.skus" :key="sku.skuId" class="choice" :class="{ on: sku.skuId === skuId }" @click="skuId = sku.skuId">
          {{ sku.spec }}
        </button>
      </div>
      <p class="muted">库存 {{ current?.stock || 0 }}<template v-if="current?.limit?.limited"> · 每人限购 {{ current.limit.limitQty }} 件，还可买 {{ current.limit.remain }} 件</template></p>
      <div class="qty">
        <button @click="qty = Math.max(1, qty - 1)">-</button>
        <span>{{ qty }}</span>
        <button @click="qty++">+</button>
      </div>
      <div class="actions">
        <button class="ghost" :disabled="!canAdd" @click="add">加入购物车</button>
        <button class="btn" :disabled="!canBuy" @click="buy">立即购买</button>
      </div>
      <p v-if="product.attributes?.length" class="muted">
        <span v-for="item in product.attributes" :key="item.name">{{ item.name }} {{ item.value }}　</span>
      </p>
      <p>{{ product.description }}</p>
      <p class="muted">{{ product.detail }}</p>
    </section>
  </main>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, money, remainText, toast } from '../api'

const route = useRoute()
const router = useRouter()
const product = ref(null)
const skuId = ref('')
const qty = ref(1)
const fetchedAt = ref(Date.now())
const tick = ref(0)
let timer

const current = computed(() => product.value?.skus?.find((item) => item.skuId === skuId.value))
const canAdd = computed(() => {
  const sku = current.value
  if (!sku) return false
  if (sku.stock < qty.value) return false
  if (sku.limit?.limited && qty.value > sku.limit.remain) return false
  return !sku.block || sku.block === '未到开售时间，暂时无法下单'
})
const canBuy = computed(() => canAdd.value && !current.value?.pendingSale && !current.value?.block)
const countdown = computed(() => {
  tick.value
  if (!product.value?.saleStartEpoch) return ''
  return remainText(product.value.saleStartEpoch, product.value.serverNow, fetchedAt.value)
})

async function load() {
  product.value = await api('/mall/products/' + route.params.id)
  fetchedAt.value = Date.now()
  skuId.value = product.value.skus.find((item) => item.canBuy)?.skuId || product.value.skus[0]?.skuId
}
async function add() {
  if (!localStorage.getItem('yks-mall-token')) {
    router.push('/login?redirect=' + encodeURIComponent(route.fullPath))
    return
  }
  await api('/mall/cart', { method: 'POST', body: { skuId: skuId.value, quantity: qty.value } })
  toast('已加入购物车')
}
function buy() {
  if (!localStorage.getItem('yks-mall-token')) {
    router.push('/login?redirect=' + encodeURIComponent(route.fullPath))
    return
  }
  router.push('/checkout?skuId=' + skuId.value + '&qty=' + qty.value)
}
onMounted(() => {
  load()
  timer = setInterval(() => { tick.value++ }, 1000)
})
onUnmounted(() => clearInterval(timer))
</script>
