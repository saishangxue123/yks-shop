<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in phases" :key="tab.value" :class="{ active: phase === tab.value }" @click="switchPhase(tab.value)">
        {{ tab.label }}
      </button>
      <span class="spacer"></span>
      <el-button type="primary" @click="open">新建直降</el-button>
    </div>
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="活动">
          <el-input v-model="keyword" clearable placeholder="名称、商品或 SKU" style="width: 240px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="keyword = ''; load()">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column label="活动" min-width="180">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="id-sub">ID {{ row.id }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商品规格" min-width="180">
          <template #default="{ row }">
            <div>{{ row.productName }}</div>
            <div class="id-sub">{{ row.spec }} · {{ row.skuId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="价格" width="140">
          <template #default="{ row }">
            <div>¥{{ money(row.discountPrice) }}</div>
            <div class="id-sub">原价 ¥{{ money(row.originPrice) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="活动时间" min-width="210">
          <template #default="{ row }">
            <div>{{ row.startTime }}</div>
            <div class="id-sub">至 {{ row.endTime }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="phaseType(row.phase)" effect="plain">{{ row.phaseText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.phase !== 'DISABLED'" link type="danger" @click="disable(row)">失效</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-dialog v-model="visible" title="新建单品直降" width="640px">
      <el-alert title="直降价必须低于规格原价。同一规格的启用活动不能时间重叠。券会叠在直降之后的价格上。" type="info" show-icon :closable="false" style="margin-bottom: 16px" />
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" placeholder="例如 春日杯盏直降" /></el-form-item>
        <el-form-item label="规格">
          <el-select v-model="form.skuId" filterable remote :remote-method="searchSku" style="width: 100%" placeholder="搜索商品或规格" @change="onSku">
            <el-option v-for="sku in skuOptions" :key="sku.skuId" :value="sku.skuId" :label="sku.productName + ' / ' + sku.spec + ' ¥' + sku.price" />
          </el-select>
        </el-form-item>
        <el-form-item label="直降价">
          <el-input-number v-model="form.discountPrice" :min="0.01" :precision="2" />
          <span v-if="picked" class="muted">原价 ¥{{ picked.price }}</span>
        </el-form-item>
        <el-form-item label="时间">
          <el-date-picker v-model="form.range" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import http, { money, shiftDays } from '../api'

const phases = [
  { label: '全部', value: '' },
  { label: '进行中', value: 'RUNNING' },
  { label: '未开始', value: 'NOT_STARTED' },
  { label: '已结束', value: 'ENDED' },
  { label: '已失效', value: 'DISABLED' }
]
const keyword = ref('')
const phase = ref('')
const list = ref([])
const visible = ref(false)
const skuOptions = ref([])
const form = reactive({ name: '', skuId: '', discountPrice: 1, range: [shiftDays(0), shiftDays(7)] })
const picked = computed(() => skuOptions.value.find((item) => item.skuId === form.skuId))

function phaseType(value) {
  return { RUNNING: 'success', NOT_STARTED: 'warning', ENDED: 'info', DISABLED: 'info' }[value] || 'info'
}
function switchPhase(value) {
  phase.value = value
  load()
}
async function load() {
  const data = await http.get('/admin/discounts', { params: { keyword: keyword.value, phase: phase.value, page: 1, size: 50 } })
  list.value = data.list
}
async function searchSku(text) {
  skuOptions.value = await http.get('/admin/skus', { params: { keyword: text } })
}
function onSku() {
  if (picked.value) form.discountPrice = Math.max(0.01, Number((picked.value.price * 0.8).toFixed(2)))
}
async function open() {
  form.name = ''
  form.skuId = ''
  form.discountPrice = 1
  form.range = [shiftDays(0), shiftDays(7)]
  await searchSku('')
  visible.value = true
}
async function save() {
  await http.post('/admin/discounts', {
    name: form.name,
    skuId: form.skuId,
    discountPrice: form.discountPrice,
    startTime: form.range?.[0],
    endTime: form.range?.[1]
  })
  visible.value = false
  load()
}
async function disable(row) {
  await ElMessageBox.confirm('失效后新订单不再享受这个直降价。已创建的订单仍按当时的成交价。', '设为失效')
  await http.post('/admin/discounts/' + row.id + '/disable')
  load()
}
onMounted(load)
</script>
