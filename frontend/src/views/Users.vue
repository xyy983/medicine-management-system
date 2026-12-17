<template>
  <el-card shadow="never">
    <div class="glass-toolbar">
      <div class="glass-toolbar-title">
        <span>系统员工账号列表</span>
        <span class="glass-toolbar-sub">
          共 {{ list.length }} 位 · 在职 {{ activeCount }} 位（离职账号自动失效，历史单据与岗位待办由同岗位新员工无缝继承）
        </span>
      </div>
      <el-button type="primary" icon="Plus" @click="openDialog()">招入新员工</el-button>
    </div>

    <el-table :data="list" stripe>
      <el-table-column prop="username" label="登录账号" width="130" />
      <el-table-column label="真实姓名" width="130">
        <template #default="{ row }">
          <span>{{ row.realName }}</span>
          <el-tag v-if="row.id === currentUser.id" type="primary" size="small" style="margin-left: 6px">当前</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="岗位角色" width="130" align="center">
        <template #default="{ row }">
          <el-tag>{{ roleMap[row.role] || row.role }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="phone" label="联系电话" width="140" />
      <el-table-column label="在职状态" width="95" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '在职' : '已离职' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="165">
        <template #default="{ row }">
          {{ String(row.createTime || '').replace('T', ' ').slice(0, 16) }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button
            v-if="row.id !== currentUser.id"
            link
            :type="row.status === 1 ? 'danger' : 'success'"
            @click="toggleStatus(row)"
          >
            {{ row.status === 1 ? '办理离职' : '恢复在职' }}
          </el-button>
          <el-button link type="warning" @click="resetPwd(row.id)">重置密码</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑员工' : '招入新员工'" width="440px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="登录账号"><el-input v-model="form.username" :disabled="!!form.id" /></el-form-item>
        <el-form-item v-if="!form.id" label="初始密码"><el-input v-model="form.password" placeholder="留空默认123456" /></el-form-item>
        <el-form-item label="真实姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="岗位角色">
          <el-select v-model="form.role" :disabled="form.id === currentUser.id" style="width: 100%">
            <el-option label="店长/管理员" value="ADMIN" />
            <el-option label="药师/库管" value="PHARMACIST" />
            <el-option label="收银员" value="CASHIER" />
          </el-select>
        </el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="在职状态">
          <el-radio-group v-model="form.status" :disabled="form.id === currentUser.id">
            <el-radio :value="1">在职</el-radio>
            <el-radio :value="0">已离职</el-radio>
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

import { getCurrentUser } from '../router'

const list = ref([])
const dialogVisible = ref(false)
const currentUser = getCurrentUser()
const roleMap = { ADMIN: '店长/管理员', PHARMACIST: '药师/库管', CASHIER: '收银员' }
const defaultForm = () => ({ id: null, username: '', password: '', realName: '', role: 'CASHIER', phone: '', status: 1 })
const form = reactive(defaultForm())

const activeCount = computed(() => list.value.filter((u) => u.status === 1).length)

const loadList = async () => {
  const res = await request.get('/users')
  list.value = res.data
}

const openDialog = (row = null) => {
  Object.assign(form, row ? { ...row } : defaultForm())
  dialogVisible.value = true
}

const handleSave = async () => {
  if (!form.id && !form.username?.trim()) {
    ElMessage.warning('请填写登录账号')
    return
  }
  if (!form.realName?.trim()) {
    ElMessage.warning('请填写真实姓名')
    return
  }
  if (!form.id && form.password && form.password.length < 6) {
    ElMessage.warning('初始密码长度不能少于 6 位')
    return
  }
  await request.post('/users', form)
  ElMessage.success('保存成功，员工状态与登录列表已同步')
  dialogVisible.value = false
  loadList()
}

const toggleStatus = async (row) => {
  const nextStatus = row.status === 1 ? 0 : 1
  const tip =
    nextStatus === 0
      ? `确认将【${row.realName}】办理离职吗？离职后该账号将立即失效，其历史单据自动保留，岗位待办与数据将由同岗位员工无缝继承。`
      : `确认恢复【${row.realName}】为在职状态吗？`
  await ElMessageBox.confirm(tip, '员工状态变更', { type: 'warning' })
  await request.post('/users', { ...row, status: nextStatus })
  ElMessage.success(nextStatus === 0 ? '已办理离职，账号已失效' : '已恢复在职状态')
  loadList()
}

const resetPwd = async (id) => {
  await ElMessageBox.confirm('确定将该员工密码重置为 123456 吗？', '提示', { type: 'warning' })
  await request.post(`/users/${id}/reset-password`)
  ElMessage.success('密码已重置为 123456')
}

onMounted(loadList)
</script>
