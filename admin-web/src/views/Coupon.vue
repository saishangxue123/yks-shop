<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in phases" :key="tab.value" :class="{ active: phase === tab.value }" @click="phase = tab.value">
        {{ tab.label }}<span class="count">{{ countOf(tab.value) }}</span>
      </button>
      <span class="spacer"></span>
      <el-button type="primary" @click="open">新建优惠券</el-button>
    </div>
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="优惠券">
          <el-input v-model="keyword" clearable placeholder="名称" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="keyword = ''; load()">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="table-card">
      <el-table :data="shown">
        <el-table-column label="优惠券" min-width="220">
          <template #default="{ row }">
            <div>{{ row.name }}</div>
            <div class="id-sub">{{ row.description }}</div>
          </template>
        </el-table-column>
        <el-table-column label="推广方式" width="130">
          <template #default="{ row }">
            <el-tag effect="plain">{{ row.promotionText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ row.couponType === 'AMOUNT' ? '满减' : '折扣' }}</template>
        </el-table-column>
        <el-table-column label="范围" width="100">
          <template #default="{ row }">{{ row.scopeType === 'ALL' ? '全场' : '指定商品' }}</template>
        </el-table-column>
        <el-table-column label="发放进度" width="150">
          <template #default="{ row }">
            <el-progress :percentage="Math.round(row.issuedCount * 100 / Math.max(row.totalStock, 1))" :stroke-width="8" />
            <div class="id-sub">{{ row.issuedCount }} / {{ row.totalStock }} · 每人 {{ row.perUserLimit }}</div>
          </template>
        </el-table-column>
        <el-table-column label="时间" min-width="210">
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
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.promotionType === 'CROWD'" link type="primary" @click="goIssue(row)">发券</el-button>
            <el-button v-if="row.status === 'ENABLED'" link type="danger" @click="toggle(row, 'DISABLED')">停用</el-button>
            <el-button v-else link type="primary" @click="toggle(row, 'ENABLED')">启用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" title="新建优惠券" width="860px">
      <el-form label-width="100px">
        <div class="section-title">基础规则</div>
        <el-form-item label="推广方式">
          <div class="promote-cards">
            <button v-for="item in promotions" :key="item.value" type="button" class="promote-card" :class="{ active: form.promotionType === item.value }" @click="form.promotionType = item.value">
              <strong>{{ item.label }}</strong>
              <p>{{ item.desc }}</p>
            </button>
          </div>
        </el-form-item>
        <el-form-item label="名称"><el-input v-model="form.name" maxlength="64" /></el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="form.couponType">
            <el-radio value="AMOUNT">满减</el-radio>
            <el-radio value="PERCENT">折扣</el-radio>
          </el-radio-group>
        </el-form-item>
        <div class="section-title">优惠规则</div>
        <el-form-item label="门槛"><el-input-number v-model="form.thresholdAmount" :min="0" :precision="2" /></el-form-item>
        <el-form-item v-if="form.couponType === 'AMOUNT'" label="减免"><el-input-number v-model="form.discountAmount" :min="0.01" :precision="2" /></el-form-item>
        <el-form-item v-else label="折扣"><el-input-number v-model="form.discountRate" :min="1" :max="99" /> <span class="muted">90 表示 9 折</span></el-form-item>
        <el-form-item label="范围">
          <el-radio-group v-model="form.scopeType">
            <el-radio value="ALL">全场</el-radio>
            <el-radio value="PRODUCT">指定商品</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.scopeType === 'PRODUCT'" label="商品">
          <el-select v-model="form.scopeProductIds" multiple filterable style="width: 100%">
            <el-option v-for="item in products" :key="item.productId" :label="item.name" :value="item.productId" />
          </el-select>
        </el-form-item>
        <div class="section-title">发放规则</div>
        <el-form-item label="有效期">
          <el-date-picker v-model="form.range" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="发放量"><el-input-number v-model="form.totalStock" :min="1" /></el-form-item>
        <el-form-item label="每人限领"><el-input-number v-model="form.perUserLimit" :min="1" /></el-form-item>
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
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import http, { shiftDays } from '../api'

const router = useRouter()
const promotions = [
  { value: 'PUBLIC', label: '全网公开推广', desc: '所有用户可领取' },
  { value: 'NEW_USER', label: '新人券', desc: '注册时长不大于30天的用户（注册时长=当天时间-注册时间）' },
  { value: 'CROWD', label: '人群灌券', desc: '运营指定用户，通过「发券管理」定向发放到用户账户' }
]

const phases = [
  { label: '全部', value: '' },
  { label: '进行中', value: 'RUNNING' },
  { label: '未开始', value: 'NOT_STARTED' },
  { label: '已结束', value: 'ENDED' },
  { label: '已停用', value: 'DISABLED' }
]
const keyword = ref('')
const phase = ref('')
const list = ref([])
const products = ref([])
const visible = ref(false)
const form = reactive(blank())
const shown = computed(() => list.value.filter((item) => !phase.value || item.phase === phase.value))

function blank() {
  return {
    name: '',
    couponType: 'AMOUNT',
    thresholdAmount: 100,
    discountAmount: 20,
    discountRate: 90,
    scopeType: 'ALL',
    scopeProductIds: [],
    range: [shiftDays(0), shiftDays(30)],
    totalStock: 100,
    perUserLimit: 1,
    promotionType: 'PUBLIC'
  }
}
function countOf(value) {
  return value ? list.value.filter((item) => item.phase === value).length : list.value.length
}
function phaseType(value) {
  return { RUNNING: 'success', NOT_STARTED: 'warning', ENDED: 'info', DISABLED: 'info' }[value] || 'info'
}
async function load() {
  const data = await http.get('/admin/coupons', { params: { keyword: keyword.value, page: 1, size: 50 } })
  list.value = data.list
}
async function open() {
  Object.assign(form, blank())
  const data = await http.get('/admin/products', { params: { status: 1, page: 1, size: 50 } })
  products.value = data.list
  visible.value = true
}
async function save() {
  await http.post('/admin/coupons', { ...form, startTime: form.range?.[0], endTime: form.range?.[1] })
  visible.value = false
  load()
}
async function toggle(row, status) {
  await ElMessageBox.confirm(status === 'DISABLED' ? '停用后不能再领取，已领取的券在有效期内仍可使用。' : '重新启用这张券？', '确认')
  await http.post('/admin/coupons/' + row.id + '/status', { status })
  load()
}
function goIssue(row) {
  router.push({ path: '/coupon-issue', query: { templateId: row.id } })
}
onMounted(load)
</script>
