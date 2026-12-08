<template>
  <main class="page agent">
    <section class="hero">
      <h1>导购</h1>
      <p>回复由大模型根据工具结果生成。刷新后仍能看到这次登录以来的对话。</p>
    </section>
    <section ref="log" class="box log">
      <article v-for="(item, index) in messages" :key="index" class="bubble" :class="item.role">
        <p>{{ item.text }}</p>
        <div v-if="item.steps?.length" class="steps">
          <span v-for="(step, stepIndex) in item.steps" :key="stepIndex" class="step">{{ step.summary }}</span>
        </div>
        <div v-if="item.products?.length" class="agent-cards">
          <router-link v-for="product in item.products" :key="product.productId" class="agent-card" :to="'/product/' + product.productId">
            <div class="mini" :style="{ background: product.coverTone }">{{ product.coverLabel }}</div>
            <div>
              <strong>{{ product.name }}</strong>
              <div class="muted">{{ product.specText || product.description }}</div>
              <div class="price">¥{{ money(product.discountPrice || product.price) }}</div>
            </div>
          </router-link>
        </div>
        <div v-if="item.order" class="agent-order">
          <router-link :to="'/orders/' + item.order.orderNo">{{ item.order.orderNo }}</router-link>
          <span>{{ item.order.statusText }} · ¥{{ money(item.order.payAmount) }}</span>
        </div>
        <div v-if="item.orders?.length" class="agent-order-list">
          <router-link v-for="order in item.orders" :key="order.orderNo" :to="'/orders/' + order.orderNo">
            {{ order.orderNo }} · {{ order.statusText }} · ¥{{ money(order.payAmount) }}
          </router-link>
        </div>
        <ol v-if="item.logistics?.traces?.length" class="traces">
          <li v-for="trace in item.logistics.traces" :key="trace.time + trace.text">
            <span>{{ trace.time }}</span> {{ trace.text }}
          </li>
        </ol>
      </article>
    </section>
    <div class="composer">
      <div class="prompts">
        <button v-for="prompt in prompts" :key="prompt" class="chip" @click="send(prompt)">{{ prompt }}</button>
      </div>
      <form class="agent-form" @submit.prevent="send(draft)">
        <input v-model="draft" placeholder="比如：买一个雾白马克杯" />
        <button class="btn" :disabled="sending || !draft.trim()">发送</button>
      </form>
    </div>
  </main>
</template>

<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { api, money } from '../api'

const prompts = ['有什么商品', '介绍雾白陶瓷马克杯', '买1个雾白马克杯', '我的订单']
const draft = ref('')
const sending = ref(false)
const log = ref(null)
const greeting = {
  role: 'bot',
  text: '我是这个市集的导购。我会按你的话选择工具，再根据工具结果回答。可以让我列商品、介绍一件、报价，确认后再下单、支付、查订单和物流。'
}
const messages = ref([greeting])

function fromHistory(item) {
  return {
    role: item.role,
    text: item.text,
    steps: item.steps,
    products: item.products,
    order: item.order,
    orders: item.orders,
    logistics: item.logistics
  }
}

async function scrollDown() {
  await nextTick()
  const box = log.value
  if (box) box.scrollTop = box.scrollHeight
}

async function loadHistory() {
  const data = await api('/mall/agent/history')
  messages.value = data.length ? data.map(fromHistory) : [greeting]
  scrollDown()
}

async function send(text) {
  const message = (text || '').trim()
  if (!message || sending.value) return
  messages.value.push({ role: 'user', text: message })
  draft.value = ''
  sending.value = true
  scrollDown()
  try {
    const data = await api('/mall/agent/chat', { method: 'POST', body: { message } })
    messages.value.push({
      role: 'bot',
      text: data.reply,
      steps: data.steps,
      products: data.products,
      order: data.order,
      orders: data.orders,
      logistics: data.logistics
    })
  } catch (error) {
    messages.value.push({ role: 'bot', text: error.message || '没有完成这次请求' })
  } finally {
    sending.value = false
    scrollDown()
  }
}

onMounted(loadHistory)
</script>
