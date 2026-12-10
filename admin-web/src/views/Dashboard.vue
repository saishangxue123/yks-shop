<template>
  <div>
    <div class="stat-grid">
      <div class="stat"><span>在售商品</span><b>{{ data.onSaleProducts || 0 }}</b></div>
      <div class="stat"><span>待支付订单</span><b>{{ data.pendingPay || 0 }}</b></div>
      <div class="stat"><span>待发货</span><b>{{ data.waitShip || 0 }}</b></div>
      <div class="stat"><span>进行中的直降</span><b>{{ data.runningDiscounts || 0 }}</b></div>
      <div class="stat"><span>今日订单</span><b>{{ data.todayOrders || 0 }}</b></div>
      <div class="stat"><span>今日成交额</span><b>{{ money(data.todayPayAmount) }}</b></div>
    </div>
    <div class="panel" style="margin-top: 12px">
      <h3>这套演示里可以看的规则</h3>
      <p>单品直降把 SKU 原价换成促销价。优惠券在直降后的金额上满减或打折，一单只用一张。</p>
      <p>限时开售前可以浏览和加购，不能提交订单。限购在创建订单时占用，支付后记为已消耗，未支付取消会释放。</p>
      <p class="muted">买家账号 demo / demo123（手机 13800138001），另一个买家 buyer / buyer123（手机 13800138002），用来对比限购是按人计算的。</p>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import http, { money } from '../api'

const data = reactive({})
onMounted(async () => Object.assign(data, await http.get('/admin/dashboard')))
</script>
