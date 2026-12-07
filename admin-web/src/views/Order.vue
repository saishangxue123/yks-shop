<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{ active: query.status === tab.value }" @click="switchTab(tab.value)">
        {{ tab.label }}<span class="count">{{ counts[tab.key] ?? 0 }}</span>
      </button>
    </div>
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="订单号">
          <el-input v-model="query.orderNo" clearable placeholder="订单号" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="query.orderNo = ''; query.page = 1; load()">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column prop="orderNo" label="订单号" min-width="190" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="tagType(row.status)" effect="plain">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="180">
          <template #default="{ row }">
            <div>应付 ¥{{ money(row.payAmount) }}</div>
            <div class="id-sub">商品 {{ money(row.goodsAmount) }} · 运费 {{ money(row.freightAmount) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="买家" width="140">
          <template #default="{ row }">
            <div>{{ row.receiverName }}</div>
            <div class="id-sub">{{ row.receiverPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="下单时间" width="170" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="open(row)">详情</el-button>
            <el-button v-if="row.status === 'PAID'" link type="primary" @click="ship(row)">发货</el-button>
            <el-button v-if="row.status === 'SHIPPED'" link type="primary" @click="finish(row)">完成</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </div>
    <el-drawer v-model="visible" title="订单详情" size="560px">
      <template v-if="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
          <el-descriptions-item label="收货人">{{ detail.receiverName }} {{ detail.receiverPhone }}</el-descriptions-item>
          <el-descriptions-item label="地址">{{ detail.address }}</el-descriptions-item>
          <el-descriptions-item label="商品金额">¥{{ money(detail.goodsAmount) }}</el-descriptions-item>
          <el-descriptions-item label="运费">¥{{ money(detail.freightAmount) }}</el-descriptions-item>
          <el-descriptions-item label="优惠券">{{ detail.couponTitle || '未使用' }} -¥{{ money(detail.couponDiscount) }}</el-descriptions-item>
          <el-descriptions-item label="应付">¥{{ money(detail.payAmount) }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.lines" style="margin-top: 16px">
          <el-table-column prop="productName" label="商品" />
          <el-table-column prop="spec" label="规格" width="100" />
          <el-table-column prop="quantity" label="数量" width="70" />
          <el-table-column label="成交价" width="100">
            <template #default="{ row }">¥{{ money(row.dealPrice) }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http, { money } from '../api'

const tabs = [
  { label: '全部', value: '', key: 'all' },
  { label: '待支付', value: 'PENDING_PAY', key: 'PENDING_PAY' },
  { label: '待发货', value: 'PAID', key: 'PAID' },
  { label: '已发货', value: 'SHIPPED', key: 'SHIPPED' },
  { label: '已完成', value: 'COMPLETED', key: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED', key: 'CANCELLED' }
]
const query = reactive({ orderNo: '', status: '', page: 1 })
const list = ref([])
const total = ref(0)
const counts = ref({})
const visible = ref(false)
const detail = ref(null)

function tagType(status) {
  return { PENDING_PAY: 'warning', PAID: 'primary', SHIPPED: 'success', COMPLETED: 'success', CANCELLED: 'info' }[status] || 'info'
}
async function load() {
  const data = await http.get('/admin/orders', { params: { ...query, status: query.status || undefined, orderNo: query.orderNo || undefined } })
  list.value = data.list
  total.value = data.total
  counts.value = await http.get('/admin/order-counts')
}
function switchTab(status) {
  query.status = status
  query.page = 1
  load()
}
async function open(row) {
  detail.value = await http.get('/admin/orders/' + row.orderNo)
  visible.value = true
}
async function ship(row) {
  await http.post('/admin/orders/' + row.orderNo + '/ship')
  load()
}
async function finish(row) {
  await http.post('/admin/orders/' + row.orderNo + '/complete')
  load()
}
onMounted(load)
</script>
