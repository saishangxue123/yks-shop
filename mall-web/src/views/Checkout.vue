<template>
  <main class="page checkout" v-if="quote">
    <section class="box">
      <h1>确认订单</h1>
      <article v-for="line in quote.lines" :key="line.skuId" class="line">
        <div class="mini" :style="{ background: line.coverTone }">{{ line.coverLabel }}</div>
        <div>
          <strong>{{ line.productName }}</strong>
          <div class="muted">{{ line.spec }} × {{ line.quantity }}</div>
          <div v-if="line.directName" class="muted">{{ line.directName }}，原价 ¥{{ money(line.originPrice) }}</div>
        </div>
        <b>¥{{ money(line.lineAmount) }}</b>
      </article>
      <h3>收货信息</h3>
      <label>收货人<input v-model="form.receiverName" /></label>
      <label>手机<input v-model="form.receiverPhone" /></label>
      <label>地址<input v-model="form.address" @change="preview" /></label>
      <label>备注<textarea v-model="form.remark" rows="2"></textarea></label>
    </section>
    <aside class="box">
      <h3>优惠券</h3>
      <div class="coupon-list">
        <button type="button" class="coupon-option" :class="{ on: couponId == null }" @click="choose(null)">
          <span class="mark"></span>
          <span>不使用优惠券</span>
          <b></b>
        </button>
        <button
          v-for="item in quote.coupons"
          :key="item.instanceId"
          type="button"
          class="coupon-option"
          :class="{ on: couponId === item.instanceId }"
          :disabled="!item.usable"
          @click="choose(item.instanceId)"
        >
          <span class="mark"></span>
          <span>
            <strong>{{ item.title }}</strong>
            <em v-if="item.recommended">推荐</em>
            <small>{{ item.usable ? item.description : item.reason }}</small>
          </span>
          <b v-if="item.usable">-¥{{ money(item.discountAmount) }}</b>
        </button>
      </div>
      <p>商品金额 ¥{{ money(quote.goodsAmount) }}</p>
      <p>运费 ¥{{ money(quote.freightAmount) }}</p>
      <p>优惠券 -¥{{ money(quote.couponDiscount) }}</p>
      <p class="price">应付 ¥{{ money(quote.payAmount) }}</p>
      <p v-if="quote.blockReason" class="notice">{{ quote.blockReason }}</p>
      <button class="btn" :disabled="!quote.canSubmit || !quote.submitToken || submitting" @click="submit">提交订单</button>
    </aside>
  </main>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, money } from '../api'

const route = useRoute()
const router = useRouter()
const quote = ref(null)
const couponId = ref(null)
const submitting = ref(false)
const fromCart = !route.query.skuId
const items = fromCart ? [] : [{ skuId: route.query.skuId, quantity: Number(route.query.qty || 1) }]
function savedAddress() {
  const saved = localStorage.getItem('yks-address')
  if (!saved || saved === '杭州市西湖区演示路 1 号') {
    return '北京市海淀区演示路 1 号'
  }
  return saved
}
const form = reactive({
  receiverName: localStorage.getItem('yks-name') || '演示买家',
  receiverPhone: localStorage.getItem('yks-phone') || '13800000000',
  address: savedAddress(),
  remark: ''
})

async function preview() {
  quote.value = await api('/mall/checkout/preview', {
    method: 'POST',
    body: { fromCart, items, couponInstanceId: couponId.value, address: form.address }
  })
}
function choose(id) {
  couponId.value = id
  preview()
}
async function submit() {
  submitting.value = true
  try {
    localStorage.setItem('yks-name', form.receiverName)
    localStorage.setItem('yks-phone', form.receiverPhone)
    localStorage.setItem('yks-address', form.address)
    const order = await api('/mall/orders', {
      method: 'POST',
      body: { fromCart, items, couponInstanceId: couponId.value, submitToken: quote.value.submitToken, ...form }
    })
    router.replace('/orders/' + order.orderNo)
  } finally {
    submitting.value = false
  }
}
onMounted(preview)
</script>
