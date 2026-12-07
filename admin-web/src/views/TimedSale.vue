<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in phases" :key="tab.value" :class="{ active: phase === tab.value }" @click="switchPhase(tab.value)">
        {{ tab.label }}
      </button>
    </div>
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="商品">
          <el-input v-model="keyword" clearable placeholder="名称或商品 ID" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="keyword = ''; load()">重置</el-button>
        </el-form-item>
      </el-form>
      <div class="id-sub">开售时间挂在商品上，没有结束时间。未上架显示未应用。新的开售时间必须晚于当前时间。</div>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column label="商品" min-width="200">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="id-sub">{{ row.productId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商品状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="saleStartTime" label="开售时间" width="180">
          <template #default="{ row }">{{ row.saleStartTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="阶段" width="110">
          <template #default="{ row }">
            <el-tag :type="phaseType(row.phase)" effect="plain">{{ row.phaseText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="edit(row)">设置</el-button>
            <el-button v-if="row.saleStartTime" link type="danger" @click="clear(row)">清除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-dialog v-model="visible" title="设置开售时间" width="460px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="商品">{{ current?.name }}</el-descriptions-item>
        <el-descriptions-item label="当前阶段">{{ current?.phaseText }}</el-descriptions-item>
      </el-descriptions>
      <div style="margin-top: 16px">
        <el-date-picker v-model="saleStartTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选择开售时间" style="width: 100%" />
      </div>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import http from '../api'

const phases = [
  { label: '全部', value: '' },
  { label: '未配置', value: 'NONE' },
  { label: '未应用', value: 'UNAPPLIED' },
  { label: '未开售', value: 'PENDING' },
  { label: '已开售', value: 'STARTED' }
]
const keyword = ref('')
const phase = ref('')
const list = ref([])
const visible = ref(false)
const current = ref(null)
const saleStartTime = ref('')

function phaseType(value) {
  return { PENDING: 'warning', STARTED: 'success', UNAPPLIED: 'info', NONE: 'info' }[value] || 'info'
}
function switchPhase(value) {
  phase.value = value
  load()
}
async function load() {
  const data = await http.get('/admin/timed-sales', { params: { keyword: keyword.value, phase: phase.value, page: 1, size: 50 } })
  list.value = data.list
}
function edit(row) {
  current.value = row
  saleStartTime.value = row.saleStartTime || ''
  visible.value = true
}
async function save() {
  await http.put('/admin/timed-sales/' + current.value.productId, { saleStartTime: saleStartTime.value })
  visible.value = false
  load()
}
async function clear(row) {
  await ElMessageBox.confirm('清除后，商品上架即可售，不再等待开售时间。', '清除开售时间')
  await http.put('/admin/timed-sales/' + row.productId, { saleStartTime: '' })
  load()
}
onMounted(load)
</script>
