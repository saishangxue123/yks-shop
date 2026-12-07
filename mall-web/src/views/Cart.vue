<template>
  <main class="page">
    <h1>购物车</h1>
    <p v-if="!cart.items.length" class="muted">还没有商品。</p>
    <article v-for="item in cart.items" :key="item.id" class="line">
      <input type="checkbox" :checked="item.selected" :disabled="!item.canSelect" @change="toggle(item, $event.target.checked)" />
      <div class="mini" :style="{ background: item.line.coverTone }">{{ item.line.coverLabel }}</div>
      <div>
        <strong>{{ item.line.productName }}</strong>
        <div class="muted">{{ item.line.spec }} · ¥{{ money(item.line.dealPrice) }}</div>
        <div v-if="item.line.directName" class="muted">{{ item.line.directName }}</div>
        <div v-if="item.line.block" class="notice">{{ item.line.block }}</div>
        <div class="qty">
          <button @click="changeQty(item, item.line.quantity - 1)">-</button>
          <span>{{ item.line.quantity }}</span>
          <button @click="changeQty(item, item.line.quantity + 1)">+</button>
          <button class="ghost" @click="remove(item)">删除</button>
        </div>
      </div>
      <b class="price">¥{{ money(item.line.lineAmount) }}</b>
    </article>
    <div class="actions" v-if="cart.items.length">
      <span>已选 {{ cart.selectedCount }} 件，合计 ¥{{ money(cart.selectedAmount) }}</span>
      <button class="btn" :disabled="!cart.selectedCount" @click="$router.push('/checkout')">去结算</button>
    </div>
  </main>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import { api, money } from '../api'

const cart = reactive({ items: [], selectedCount: 0, selectedAmount: 0 })
async function load() {
  Object.assign(cart, await api('/mall/cart'))
}
async function toggle(item, selected) {
  await api('/mall/cart/' + item.id, { method: 'PUT', body: { selected } })
  load()
}
async function changeQty(item, quantity) {
  await api('/mall/cart/' + item.id, { method: 'PUT', body: { quantity } })
  load()
}
async function remove(item) {
  await api('/mall/cart/' + item.id, { method: 'DELETE' })
  load()
}
onMounted(load)
</script>
