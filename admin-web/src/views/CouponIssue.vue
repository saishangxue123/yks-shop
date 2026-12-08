<template>
  <div class="workbench">
    <div class="status-tabs">
      <span class="spacer"></span>
      <el-button type="primary" @click="open()">新建发券</el-button>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column prop="name" label="任务" min-width="160" />
        <el-table-column prop="templateName" label="优惠券" min-width="160" />
        <el-table-column label="结果" min-width="180">
          <template #default="{ row }">
            <el-tag :type="tagType(row.status)" effect="plain">{{ row.statusText }}</el-tag>
            <div class="id-sub">成功 {{ row.successCount }} · 失败 {{ row.failCount }} / {{ row.totalCount }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" width="170" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="show(row)">明细</el-button>
            <el-button v-if="row.failCount > 0" link type="primary" @click="retry(row)">重试</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="visible" title="新建发券" width="560px">
      <el-form label-width="90px">
        <el-form-item label="任务名称"><el-input v-model="form.name" maxlength="64" /></el-form-item>
        <el-form-item label="优惠券">
          <el-select v-model="form.templateId" style="width: 100%" placeholder="选择人群灌券">
            <el-option v-for="item in crowdCoupons" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="发放用户">
          <el-select v-model="form.userIds" multiple filterable style="width: 100%" placeholder="最多 100 人">
            <el-option v-for="user in buyers" :key="user.id" :label="user.nickname + ' / ' + user.username" :value="user.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">发放</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" :title="detail?.name || '发券明细'" width="720px">
      <div v-if="detail" class="id-sub" style="margin-bottom: 12px">
        {{ detail.templateName }} · {{ detail.statusText }} · 成功 {{ detail.successCount }} / 失败 {{ detail.failCount }}
      </div>
      <el-table :data="detail?.items || []">
        <el-table-column label="用户" min-width="180">
          <template #default="{ row }">{{ row.nickname }} / {{ row.username }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" effect="plain">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="failReason" label="说明" min-width="220" />
      </el-table>
      <template #footer>
        <el-button v-if="detail?.failCount > 0" type="primary" @click="retry(detail)">重试失败用户</el-button>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '../api'

const route = useRoute()
const list = ref([])
const total = ref(0)
const page = ref(1)
const coupons = ref([])
const buyers = ref([])
const visible = ref(false)
const saving = ref(false)
const detailVisible = ref(false)
const detail = ref(null)
const form = reactive({ name: '', templateId: null, userIds: [] })
const crowdCoupons = computed(() => coupons.value.filter((item) => item.promotionType === 'CROWD' && item.phase === 'RUNNING'))

async function load() {
  const data = await http.get('/admin/coupon-issue-tasks', { params: { page: page.value, size: 10 } })
  list.value = data.list
  total.value = data.total
}
async function open(templateId) {
  const data = await http.get('/admin/coupons', { params: { page: 1, size: 50 } })
  coupons.value = data.list
  buyers.value = await http.get('/admin/users')
  form.name = ''
  form.templateId = templateId || crowdCoupons.value[0]?.id || null
  form.userIds = []
  visible.value = true
}
async function save() {
  saving.value = true
  try {
    detail.value = await http.post('/admin/coupon-issue-tasks', { ...form })
    visible.value = false
    detailVisible.value = true
    load()
  } finally {
    saving.value = false
  }
}
async function show(row) {
  detail.value = await http.get('/admin/coupon-issue-tasks/' + row.id)
  detailVisible.value = true
}
async function retry(row) {
  detail.value = await http.post('/admin/coupon-issue-tasks/' + row.id + '/retry')
  detailVisible.value = true
  load()
}
function tagType(status) {
  if (status === 'ALL_SUCCESS') return 'success'
  if (status === 'PARTIAL') return 'warning'
  return 'danger'
}
watch(() => route.query.templateId, (templateId) => {
  if (templateId) open(Number(templateId))
}, { immediate: true })
onMounted(load)
</script>
