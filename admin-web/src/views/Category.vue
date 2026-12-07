<template>
  <div class="category-layout">
    <div class="panel tree-panel">
      <div class="attr-head">
        <strong>类目树</strong>
        <el-button type="primary" size="small" @click="openCategory(null)">新建一级</el-button>
      </div>
      <el-input v-model="keyword" placeholder="搜索类目" clearable style="margin-bottom: 8px" />
      <div class="tree-scroll">
        <el-tree
          ref="treeRef"
          :data="tree"
          node-key="id"
          default-expand-all
          :filter-node-method="filterNode"
          :props="{ label: 'name', children: 'children' }"
          highlight-current
          @node-click="select"
        >
          <template #default="{ data }">
            <span class="tree-node" :class="{ active: current?.id === data.id }">
              <span class="level-pill" :class="'l' + data.level">{{ data.level }}级</span>
              <span class="name">{{ data.name }}</span>
              <span class="ops">
                <el-button v-if="data.level < 3" link type="primary" @click.stop="openCategory(data)">下级</el-button>
                <el-button link type="primary" @click.stop="openCategory(data, true)">编辑</el-button>
                <el-button link type="danger" @click.stop="removeCategory(data)">删除</el-button>
              </span>
            </span>
          </template>
        </el-tree>
      </div>
    </div>

    <div class="panel attr-panel">
      <div v-if="!current" class="empty-block">
        <h3>选择左侧类目</h3>
        <p>三级类目上配置关键属性、销售属性和其他属性。销售属性会带进商品规格。</p>
      </div>
      <div v-else-if="current.level !== 3" class="empty-block">
        <h3>{{ pathText }}</h3>
        <p>还没到三级类目。请先补齐层级，选中三级类目后再添加属性。</p>
      </div>
      <template v-else>
        <div class="attr-head">
          <div>
            <strong>{{ pathText }}</strong>
            <div class="id-sub">属性只挂在当前三级类目上，上级属性会标记为继承</div>
          </div>
          <el-button type="primary" @click="openAttr()">新增属性</el-button>
        </div>
        <el-tabs v-model="tab">
          <el-tab-pane name="1">
            <template #label>
              <span class="tab-label"><i class="key"><Key /></i>关键属性</span>
            </template>
          </el-tab-pane>
          <el-tab-pane name="2">
            <template #label>
              <span class="tab-label"><i class="sale"><Sell /></i>销售属性</span>
            </template>
          </el-tab-pane>
          <el-tab-pane name="3">
            <template #label>
              <span class="tab-label"><i class="other"><MoreFilled /></i>其他属性</span>
            </template>
          </el-tab-pane>
        </el-tabs>
        <el-table :data="shown" border>
          <el-table-column prop="id" label="属性 ID" width="90" />
          <el-table-column prop="name" label="属性名称" width="140" />
          <el-table-column label="录入方式" width="100">
            <template #default="{ row }">
              <el-tag :type="row.inputType === 3 ? 'info' : 'primary'" effect="plain">{{ inputText(row.inputType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="allowedValues" label="可选值" min-width="180" />
          <el-table-column label="必填" width="80">
            <template #default="{ row }">
              <el-tag :type="row.required ? 'danger' : 'info'" effect="plain">{{ row.required ? '必填' : '选填' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="90">
            <template #default="{ row }">{{ row.inherited ? '继承' : '本级' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="140">
            <template #default="{ row }">
              <el-button v-if="!row.inherited" link type="primary" @click="openAttr(row)">编辑</el-button>
              <el-button v-if="!row.inherited" link type="danger" @click="removeAttr(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="!shown.length" class="empty-block">这个页签还没有属性</div>
      </template>
    </div>

    <el-dialog v-model="categoryVisible" :title="categoryForm.id ? '编辑类目' : categoryForm.parentId ? '新建子类目' : '新建一级类目'" width="420px">
      <el-form label-width="70px">
        <el-form-item label="名称"><el-input v-model="categoryForm.name" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="categoryForm.sortNo" :min="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryVisible = false">取消</el-button>
        <el-button type="primary" @click="saveCategory">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="attrVisible" :title="attrForm.id ? '编辑属性' : '新建属性'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="attrForm.name" /></el-form-item>
        <el-form-item label="录入方式">
          <el-radio-group v-model="attrForm.inputType">
            <el-radio :value="1">单选</el-radio>
            <el-radio :value="2">多选</el-radio>
            <el-radio :value="3">文本</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="attrForm.inputType !== 3" label="可选值">
          <el-input v-model="attrForm.allowedValues" placeholder="用逗号分隔，例如 雾白,墨蓝" />
        </el-form-item>
        <el-form-item label="必填"><el-switch v-model="attrForm.required" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="attrVisible = false">取消</el-button>
        <el-button type="primary" @click="saveAttr">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { Key, MoreFilled, Sell } from '@element-plus/icons-vue'
import http from '../api'

const tree = ref([])
const treeRef = ref()
const keyword = ref('')
const current = ref(null)
const attributes = ref([])
const tab = ref('1')
const categoryVisible = ref(false)
const attrVisible = ref(false)
const categoryForm = reactive({ id: null, parentId: null, name: '', sortNo: 0 })
const attrForm = reactive({ id: null, name: '', inputType: 1, allowedValues: '', required: false })

const shown = computed(() => attributes.value.filter((item) => String(item.attributeType) === tab.value))
const pathText = computed(() => {
  if (!current.value) return ''
  const names = []
  const walk = (nodes, trail) => {
    for (const node of nodes) {
      const next = [...trail, node.name]
      if (node.id === current.value.id) {
        names.push(...next)
        return true
      }
      if (node.children?.length && walk(node.children, next)) return true
    }
    return false
  }
  walk(tree.value, [])
  return names.join(' / ')
})

watch(keyword, (value) => treeRef.value?.filter(value))
function filterNode(value, data) {
  if (!value) return true
  return data.name.includes(value)
}
function inputText(type) {
  return { 1: '单选', 2: '多选', 3: '文本' }[type] || type
}
async function loadTree() {
  tree.value = await http.get('/admin/categories')
}
async function select(node) {
  current.value = node
  tab.value = '1'
  if (node.level === 3) attributes.value = await http.get('/admin/categories/' + node.id + '/attributes')
  else attributes.value = []
}
function openCategory(node, edit) {
  if (edit) {
    categoryForm.id = node.id
    categoryForm.parentId = node.parentId
    categoryForm.name = node.name
    categoryForm.sortNo = node.sortNo
  } else {
    categoryForm.id = null
    categoryForm.parentId = node?.id || null
    categoryForm.name = ''
    categoryForm.sortNo = 0
  }
  categoryVisible.value = true
}
async function saveCategory() {
  if (categoryForm.id) await http.put('/admin/categories/' + categoryForm.id, categoryForm)
  else await http.post('/admin/categories', categoryForm)
  categoryVisible.value = false
  await loadTree()
}
async function removeCategory(node) {
  await ElMessageBox.confirm('删除类目「' + node.name + '」？有子类目或商品时不能删。', '确认')
  await http.delete('/admin/categories/' + node.id)
  if (current.value?.id === node.id) current.value = null
  loadTree()
}
function openAttr(row) {
  attrForm.id = row?.id || null
  attrForm.name = row?.name || ''
  attrForm.inputType = row?.inputType || (tab.value === '2' ? 2 : 1)
  attrForm.allowedValues = row?.allowedValues || ''
  attrForm.required = row?.required || false
  attrVisible.value = true
}
async function saveAttr() {
  await http.post('/admin/category-attributes', {
    ...attrForm,
    categoryId: current.value.id,
    attributeType: Number(tab.value)
  })
  attrVisible.value = false
  select(current.value)
}
async function removeAttr(row) {
  await ElMessageBox.confirm('删除属性「' + row.name + '」？', '确认')
  await http.delete('/admin/category-attributes/' + row.id)
  select(current.value)
}
onMounted(loadTree)
</script>
