<template>
  <div class="workbench">
    <div class="status-tabs">
      <button v-for="tab in tabs" :key="tab.value" :class="{ active: query.status === tab.value }" @click="switchTab(tab.value)">
        {{ tab.label }}<span class="count">{{ counts[tab.key] ?? 0 }}</span>
      </button>
      <span class="spacer"></span>
      <el-button type="primary" @click="open()">新建商品</el-button>
    </div>
    <div class="filter-card">
      <el-form inline>
        <el-form-item label="商品">
          <el-input v-model="query.keyword" placeholder="名称或商品 ID" clearable style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="table-card">
      <el-table :data="list">
        <el-table-column label="商品" min-width="240">
          <template #default="{ row }">
            <div class="goods-cell">
              <div class="cover-dot" :style="{ background: row.coverTone }">{{ row.coverLabel }}</div>
              <div>
                <div>{{ row.name }}</div>
                <div class="id-sub">{{ row.productId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="类目" min-width="180" />
        <el-table-column label="价格" width="100">
          <template #default="{ row }">¥{{ money(row.price) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'info' : 'warning'" effect="plain">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开售" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.salePhase !== 'NONE'" effect="plain">{{ row.salePhaseText }}</el-tag>
            <span v-else class="id-sub">未配置</span>
          </template>
        </el-table-column>
        <el-table-column label="规格 / 库存" min-width="220">
          <template #default="{ row }">
            <div v-for="sku in row.skus" :key="sku.skuId" class="sku-stock">
              <span class="id-sub">{{ sku.spec }} · {{ sku.stock }}</span>
              <el-button link type="primary" @click="openStock(sku.skuId)">明细</el-button>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="open(row)">编辑</el-button>
            <el-button v-if="row.status !== 1" link type="primary" @click="changeStatus(row, 1)">上架</el-button>
            <el-button v-else link type="danger" @click="changeStatus(row, 2)">下架</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="visible" :title="form.productId ? '编辑商品' : '新建商品'" width="860px">
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="类目">
          <el-cascader v-model="form.categoryId" :options="tree" :props="cascaderProps" clearable style="width: 360px" @change="onCategory" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">草稿</el-radio>
            <el-radio :value="1">售卖中</el-radio>
            <el-radio :value="2">已下架</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="发货">
          <el-radio-group v-model="form.shippingMode">
            <el-radio :value="2">现货</el-radio>
            <el-radio :value="1">预售</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="运费">
          <el-radio-group v-model="form.freightSetting">
            <el-radio :value="1">统一运费</el-radio>
            <el-radio :value="2">运费模板</el-radio>
          </el-radio-group>
          <el-input-number v-if="form.freightSetting === 1" v-model="form.freightFee" :min="0" :precision="2" style="margin-left: 12px" />
          <el-select v-else v-model="form.freightTemplateId" placeholder="选择模板" style="width: 220px; margin-left: 12px">
            <el-option v-for="item in templates" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-for="attr in textAttributes" :key="attr.id" :label="attr.name">
          <el-select v-if="attr.inputType !== 3" v-model="form.attributes[attr.id]" clearable style="width: 240px">
            <el-option v-for="opt in split(attr.allowedValues)" :key="opt" :label="opt" :value="opt" />
          </el-select>
          <el-input v-else v-model="form.attributes[attr.id]" style="width: 240px" />
          <span class="muted">{{ attr.attributeType === 1 ? '关键属性' : '其他属性' }}{{ attr.required ? ' · 必填' : '' }}</span>
        </el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" type="textarea" /></el-form-item>
        <el-form-item label="详情"><el-input v-model="form.detail" type="textarea" /></el-form-item>
        <el-form-item label="封面">
          <el-color-picker v-model="form.coverTone" />
          <el-input v-model="form.coverLabel" maxlength="2" style="width: 80px; margin-left: 8px" placeholder="字" />
        </el-form-item>

        <el-form-item label="商品规格">
          <div class="spec-box">
            <div class="spec-head">
              <span>最多 3 种规格。销售属性会自动带入，预设值默认选中。</span>
              <el-button :disabled="specList.length >= 3" @click="addSpec">添加规格类型 ({{ specList.length }}/3)</el-button>
            </div>
            <div v-for="(spec, index) in specList" :key="index" class="spec-row">
              <el-select v-model="spec.name" filterable allow-create default-first-option placeholder="规格类型" style="width: 160px" @change="onSpecName(spec)">
                <el-option v-for="item in salesAttributes" :key="item.id" :label="item.name" :value="item.name" />
              </el-select>
              <el-select v-model="spec.values" multiple filterable allow-create default-first-option placeholder="规格值" style="flex: 1">
                <el-option v-for="opt in spec.options" :key="opt" :label="opt" :value="opt" />
              </el-select>
              <el-button link type="danger" @click="specList.splice(index, 1)">删除</el-button>
            </div>
            <el-button type="primary" @click="generate">生成规格明细</el-button>
            <el-table :data="form.skus" border style="margin-top: 8px">
              <el-table-column prop="spec" label="规格" />
              <el-table-column label="价格" width="160">
                <template #default="{ row }"><el-input-number v-model="row.price" :min="0.01" :precision="2" /></template>
              </el-table-column>
              <el-table-column label="库存" width="140">
                <template #default="{ row }"><el-input-number v-model="row.stock" :min="0" /></template>
              </el-table-column>
            </el-table>
            <div class="muted">改规格组合会生成新 SKU，原来的限购和直降不会跟着走。</div>
          </div>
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
import { useRouter } from 'vue-router'
import http, { money } from '../api'

const router = useRouter()

const cascaderProps = { value: 'id', label: 'name', children: 'children', emitPath: false }
const list = ref([])
const total = ref(0)
const counts = ref({})
const tabs = [
  { label: '全部', value: '', key: 'all' },
  { label: '售卖中', value: 1, key: '1' },
  { label: '已下架', value: 2, key: '2' },
  { label: '草稿', value: 0, key: '0' }
]
const tree = ref([])
const templates = ref([])
const attributes = ref([])
const specList = ref([])
const visible = ref(false)
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })
const form = reactive(blank())

const textAttributes = computed(() => attributes.value.filter((item) => item.attributeType !== 2))
const salesAttributes = computed(() => attributes.value.filter((item) => item.attributeType === 2))

function blank() {
  return {
    productId: '',
    name: '',
    categoryId: null,
    status: 0,
    shippingMode: 2,
    freightSetting: 2,
    freightFee: 0,
    freightTemplateId: null,
    description: '',
    detail: '',
    coverTone: '#e7dfd4',
    coverLabel: '品',
    sortNo: 0,
    attributes: {},
    skus: []
  }
}
function split(text) {
  return String(text || '').split(/[,，、]/).map((item) => item.trim()).filter(Boolean)
}
function trimTree(nodes) {
  return (nodes || []).map((node) => ({
    ...node,
    children: node.children?.length ? trimTree(node.children) : undefined
  }))
}
async function loadCounts() {
  counts.value = await http.get('/admin/product-counts')
}
async function load() {
  const data = await http.get('/admin/products', { params: { ...query, status: query.status === '' ? undefined : query.status } })
  list.value = data.list
  total.value = data.total
  loadCounts()
}
function switchTab(status) {
  query.status = status
  query.page = 1
  load()
}
function reset() {
  query.keyword = ''
  query.page = 1
  load()
}
function openStock(skuId) {
  router.push({ path: '/stock-log', query: { skuId } })
}
async function onCategory(id) {
  if (!id) {
    attributes.value = []
    specList.value = []
    form.skus = []
    return
  }
  attributes.value = await http.get('/admin/categories/' + id + '/attributes')
  const next = {}
  for (const attr of textAttributes.value) next[attr.id] = form.attributes[attr.id] || ''
  form.attributes = next
  specList.value = salesAttributes.value.slice(0, 3).map((attr) => ({
    attributeId: attr.id,
    name: attr.name,
    options: split(attr.allowedValues),
    values: split(attr.allowedValues)
  }))
  generate()
}
function addSpec() {
  specList.value.push({ attributeId: null, name: '', options: [], values: [] })
}
function onSpecName(spec) {
  const found = salesAttributes.value.find((item) => item.name === spec.name)
  spec.attributeId = found?.id || null
  spec.options = found ? split(found.allowedValues) : []
  if (!spec.values.length) spec.values = [...spec.options]
}
function generate() {
  const specs = specList.value.filter((item) => item.name && item.values.length)
  if (!specs.length) {
    form.skus = []
    return
  }
  let rows = [{ parts: [] }]
  for (const spec of specs) {
    const next = []
    for (const row of rows) {
      for (const value of spec.values) {
        next.push({
          parts: [...row.parts, { attributeId: spec.attributeId, attributeName: spec.name, value }]
        })
      }
    }
    rows = next
  }
  const previous = new Map(form.skus.map((item) => [item.spec, item]))
  form.skus = rows.map((row) => {
    const spec = row.parts.map((item) => item.value).join(' / ')
    const old = previous.get(spec)
    return {
      skuId: old?.skuId || null,
      spec,
      price: old?.price || 1,
      stock: old?.stock || 0,
      specValues: row.parts
    }
  })
}
function specsFromSkus(skus) {
  const map = new Map()
  for (const sku of skus) {
    const values = sku.specValues?.length ? sku.specValues : [{ attributeName: '规格', attributeId: null, value: sku.spec }]
    for (const value of values) {
      if (!map.has(value.attributeName)) {
        map.set(value.attributeName, { attributeId: value.attributeId, name: value.attributeName, options: [], values: [] })
      }
      const spec = map.get(value.attributeName)
      if (!spec.values.includes(value.value)) spec.values.push(value.value)
    }
  }
  specList.value = [...map.values()].slice(0, 3)
  for (const spec of specList.value) {
    const found = salesAttributes.value.find((item) => item.name === spec.name)
    if (found) {
      spec.attributeId = found.id
      spec.options = split(found.allowedValues)
    }
  }
}
async function open(row) {
  tree.value = trimTree(await http.get('/admin/categories'))
  templates.value = await http.get('/admin/freight-templates')
  if (!row) {
    Object.assign(form, blank())
    attributes.value = []
    specList.value = []
    if (templates.value[0]) form.freightTemplateId = templates.value[0].id
  } else {
    const detail = await http.get('/admin/products/' + row.productId)
    Object.assign(form, blank(), detail, {
      skus: detail.skus.map((sku) => ({ ...sku })),
      attributes: Object.fromEntries((detail.attributes || []).map((item) => [item.attributeId, item.value]))
    })
    attributes.value = await http.get('/admin/categories/' + detail.categoryId + '/attributes')
    specsFromSkus(detail.skus)
  }
  visible.value = true
}
async function save() {
  await (form.productId ? http.put('/admin/products/' + form.productId, payload()) : http.post('/admin/products', payload()))
  visible.value = false
  load()
}
function payload() {
  return {
    ...form,
    attributes: Object.entries(form.attributes).map(([attributeId, value]) => ({ attributeId: Number(attributeId), value })),
    skus: form.skus.map((sku) => ({
      skuId: sku.skuId || null,
      spec: sku.spec,
      price: sku.price,
      stock: sku.stock,
      specValues: sku.specValues || []
    }))
  }
}
async function changeStatus(row, status) {
  await http.post('/admin/products/' + row.productId + '/status', { status })
  load()
}
onMounted(load)
</script>
