<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{ active: status === tab.value }" @click="status = tab.value">
        {{ tab.label }}<span class="count">{{ countOf(tab.value) }}</span>
      </button>
      <span class="spacer"></span>
      <el-button type="primary" @click="open">新建限购</el-button>
    </div>
    <el-alert title="按 SKU 限制每个用户累计可买件数。购物车不占额度，提交订单后占用，支付后转为已消耗，未支付取消会释放。停用后再新建从 0 开始计。" type="info" show-icon :closable="false" />
    <div class="table-card">
      <el-table :data="shown">
        <el-table-column label="商品规格" min-width="220">
          <template #default="{ row }">
            <div>{{ row.productName }}</div>
            <div class="id-sub">{{ row.spec }} · {{ row.skuId }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="limitQty" label="每人可买" width="110" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" effect="plain">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'ENABLED'" link type="primary" @click="edit(row)">改件数</el-button>
            <el-button v-if="row.status === 'ENABLED'" link type="danger" @click="disable(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <el-dialog v-model="visible" :title="form.id ? '修改限购件数' : '新建限购'" width="560px">
      <el-form label-width="80px">
        <el-form-item v-if="!form.id" label="规格">
          <el-select v-model="form.skuId" filterable remote :remote-method="searchSku" style="width: 100%" placeholder="搜索商品或规格">
            <el-option v-for="sku in skuOptions" :key="sku.skuId" :value="sku.skuId" :label="sku.productName + ' / ' + sku.spec + ' · ' + sku.skuId" />
          </el-select>
        </el-form-item>
        <el-form-item label="件数"><el-input-number v-model="form.limitQty" :min="1" /></el-form-item>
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
import http from '../api'

const tabs = [
  { label: '全部', value: '' },
  { label: '生效中', value: 'ENABLED' },
  { label: '已失效', value: 'DISABLED' }
]
const status = ref('')
const list = ref([])
const visible = ref(false)
const skuOptions = ref([])
const form = reactive({ id: null, skuId: '', limitQty: 1 })
const shown = computed(() => list.value.filter((item) => !status.value || item.status === status.value))

function countOf(value) {
  return value ? list.value.filter((item) => item.status === value).length : list.value.length
}
async function load() {
  const data = await http.get('/admin/purchase-limits', { params: { page: 1, size: 50 } })
  list.value = data.list
}
async function searchSku(keyword) {
  skuOptions.value = await http.get('/admin/skus', { params: { keyword } })
}
async function open() {
  form.id = null
  form.skuId = ''
  form.limitQty = 1
  await searchSku('')
  visible.value = true
}
function edit(row) {
  form.id = row.id
  form.limitQty = row.limitQty
  visible.value = true
}
async function save() {
  if (form.id) await http.put('/admin/purchase-limits/' + form.id, { limitQty: form.limitQty })
  else await http.post('/admin/purchase-limits', { skuId: form.skuId, limitQty: form.limitQty })
  visible.value = false
  load()
}
async function disable(row) {
  await ElMessageBox.confirm('停用后新订单不再按这条规则限购。已占用的额度仍留在旧规则上，新建会从 0 开始。', '停用限购')
  await http.post('/admin/purchase-limits/' + row.id + '/disable')
  load()
}
onMounted(load)
</script>
