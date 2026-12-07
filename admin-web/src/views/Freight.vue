<template>
  <div class="panel">
    <div class="toolbar">
      <el-button type="primary" @click="open()">新建运费模板</el-button>
    </div>
    <el-table :data="list" border>
      <el-table-column prop="name" label="模板名称" min-width="140" />
      <el-table-column label="发货地址" min-width="180">
        <template #default="{ row }">{{ row.province }}{{ row.city }}{{ row.district }}</template>
      </el-table-column>
      <el-table-column prop="bearFreightText" label="计费方式" width="120" />
      <el-table-column label="默认运费" width="110">
        <template #default="{ row }">{{ money(row.defaultFreightFee) }}</template>
      </el-table-column>
      <el-table-column label="配送区域" min-width="220">
        <template #default="{ row }">
          <div v-for="rule in row.rules" :key="rule.destinationName">{{ rule.destinationName }} ¥{{ money(rule.freightFee) }}</div>
          <span v-if="!row.rules.length" class="muted">按默认运费</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button link type="primary" @click="open(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" :title="form.id ? '编辑运费模板' : '新建运费模板'" width="640px">
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="发货地">
          <el-input v-model="form.province" placeholder="省" style="width: 120px" />
          <el-input v-model="form.city" placeholder="市" style="width: 120px; margin-left: 8px" />
          <el-input v-model="form.district" placeholder="区" style="width: 120px; margin-left: 8px" />
        </el-form-item>
        <el-form-item label="计费">
          <el-radio-group v-model="form.bearFreight">
            <el-radio :value="1">包邮</el-radio>
            <el-radio :value="0">自定义运费</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.bearFreight === 0" label="默认运费">
          <el-input-number v-model="form.defaultFreightFee" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item v-if="form.bearFreight === 0" label="区域运费">
          <div v-for="(rule, index) in form.rules" :key="index" style="display: flex; gap: 8px; margin-bottom: 8px">
            <el-input v-model="rule.destinationName" placeholder="省份用顿号分隔，如 浙江、江苏、上海" />
            <el-input-number v-model="rule.freightFee" :min="0" :precision="2" />
            <el-button link type="danger" @click="form.rules.splice(index, 1)">删除</el-button>
          </div>
          <el-button @click="form.rules.push({ destinationName: '', freightFee: 0 })">加一组区域</el-button>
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessageBox } from 'element-plus'
import http, { money } from '../api'

const list = ref([])
const visible = ref(false)
const form = reactive(blank())

function blank() {
  return { id: null, name: '', province: '', city: '', district: '', bearFreight: 0, defaultFreightFee: 8, rules: [] }
}
async function load() {
  list.value = await http.get('/admin/freight-templates')
}
function open(row) {
  Object.assign(form, blank(), row ? { ...row, rules: (row.rules || []).map((item) => ({ ...item })) } : {})
  visible.value = true
}
async function save() {
  await http.post('/admin/freight-templates', form)
  visible.value = false
  load()
}
async function remove(row) {
  await ElMessageBox.confirm('删除模板「' + row.name + '」？', '确认')
  await http.delete('/admin/freight-templates/' + row.id)
  load()
}
onMounted(load)
</script>
