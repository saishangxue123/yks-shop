<template>
  <div class="workbench">
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="SKU">
          <el-input v-model="query.skuId" clearable placeholder="规格 ID" style="width: 180px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="单号">
          <el-input v-model="query.bizNo" clearable placeholder="订单号" style="width: 220px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column prop="createdAt" label="时间" width="170" />
        <el-table-column prop="skuId" label="SKU" width="110" />
        <el-table-column prop="productId" label="商品" width="110" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag :type="tagType(row.orderAction)" effect="plain">{{ row.orderActionText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变更" width="90">
          <template #default="{ row }">{{ signed(row.changeQty) }}</template>
        </el-table-column>
        <el-table-column label="变更前" width="90" prop="stockBefore" />
        <el-table-column label="变更后" width="90" prop="stockAfter" />
        <el-table-column prop="bizNo" label="单号" min-width="180" />
        <el-table-column prop="remark" label="说明" min-width="140" />
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../api'

const route = useRoute()
const router = useRouter()
const list = ref([])
const total = ref(0)
const query = reactive({ skuId: '', bizNo: '', page: 1, size: 10 })

watch(() => route.query.skuId, (skuId) => {
  query.skuId = skuId || ''
  query.page = 1
  load()
}, { immediate: true })

function search() {
  query.page = 1
  router.replace({ path: '/stock-log', query: { skuId: query.skuId || undefined, bizNo: query.bizNo || undefined } })
  load()
}
function reset() {
  query.skuId = ''
  query.bizNo = ''
  query.page = 1
  router.replace({ path: '/stock-log' })
  load()
}
async function load() {
  const data = await http.get('/admin/stock-logs', {
    params: {
      skuId: query.skuId || undefined,
      bizNo: query.bizNo || undefined,
      page: query.page,
      size: query.size
    }
  })
  list.value = data.list
  total.value = data.total
}
function signed(value) {
  return value > 0 ? `+${value}` : String(value)
}
function tagType(action) {
  if (action === 'DEDUCT') return 'danger'
  if (action === 'RELEASE') return 'success'
  return 'info'
}
</script>
