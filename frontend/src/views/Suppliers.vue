<template>
  <el-card shadow="never">
    <div class="glass-toolbar">
      <div class="search-group">
        <el-input v-model="keyword" placeholder="搜索供应商名称或联系人" prefix-icon="Search" clearable style="width: 240px" @keyup.enter="loadList" />
        <el-button type="primary" @click="loadList">查询</el-button>
      </div>
      <el-button type="success" icon="Plus" @click="openDialog()">新增供应商</el-button>
    </div>

    <el-table :data="list" stripe>
      <el-table-column prop="name" label="供应商名称" min-width="180" />
      <el-table-column prop="contactPerson" label="联系人" width="100" />
      <el-table-column prop="phone" label="联系电话" width="140" />
      <el-table-column prop="licenseNo" label="经营许可证号" width="150" />
      <el-table-column prop="address" label="联系地址" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '合作中' : '已停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="130" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button link type="danger" @click="handleDelete(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑供应商' : '新增供应商'" width="500px">
      <el-form :model="form" label-width="105px">
        <el-form-item label="供应商名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="form.contactPerson" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="经营许可证号"><el-input v-model="form.licenseNo" /></el-form-item>
        <el-form-item label="联系地址"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="合作状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">合作中</el-radio>
            <el-radio :value="0">已停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const list = ref([])
const keyword = ref('')
const dialogVisible = ref(false)
const defaultForm = () => ({ id: null, name: '', contactPerson: '', phone: '', licenseNo: '', address: '', status: 1 })
const form = reactive(defaultForm())

const loadList = async () => {
  const res = await request.get('/suppliers', { params: { keyword: keyword.value } })
  list.value = res.data
}

const openDialog = (row = null) => {
  Object.assign(form, row ? { ...row } : defaultForm())
  dialogVisible.value = true
}

const handleSave = async () => {
  if (!form.name?.trim()) {
    ElMessage.warning('请填写供应商名称')
    return
  }
  await request.post('/suppliers', form)
  ElMessage.success('保存成功')
  dialogVisible.value = false
  loadList()
}

const handleDelete = async (id) => {
  await ElMessageBox.confirm('确定删除该供应商吗？', '提示', { type: 'warning' })
  await request.delete(`/suppliers/${id}`)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; }
.search-group { display: flex; gap: 10px; }
</style>
