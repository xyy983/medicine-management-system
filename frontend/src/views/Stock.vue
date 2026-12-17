<template>
  <el-card shadow="never">
    <div class="glass-toolbar">
      <div class="search-group">
        <el-input v-model="keyword" placeholder="搜索药品名称或生产批号" prefix-icon="Search" clearable style="width: 240px" @keyup.enter="loadList" />
        <el-radio-group v-model="filterMode">
          <el-radio-button value="ALL">全部批次</el-radio-button>
          <el-radio-button value="NEAR">近效期(≤90天)</el-radio-button>
          <el-radio-button value="EXPIRED">已过期</el-radio-button>
          <el-radio-button value="LOCKED">已禁售</el-radio-button>
        </el-radio-group>
        <el-button type="primary" @click="loadList">查询</el-button>
      </div>
    </div>

    <el-table :data="filteredList" stripe>
      <el-table-column label="药品名称" min-width="190">
        <template #default="{ row }">
          <div>
            <div style="font-weight: 600; color: #1e293b">{{ row.medicineName }}</div>
            <div style="font-size: 11.5px; color: #7b8a9b" class="tabular-nums">{{ row.medicineCode }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="spec" label="规格" width="130" />
      <el-table-column prop="batchNo" label="生产批号" width="115" />
      <el-table-column prop="supplierName" label="供货商" min-width="140" show-overflow-tooltip />
      <el-table-column prop="manufactureDate" label="生产日期" width="110" />
      <el-table-column prop="expireDate" label="有效期至" width="110" />
      <el-table-column label="状态" width="155" align="center">
        <template #default="{ row }">
          <div style="display: inline-flex; gap: 4px; align-items: center; flex-wrap: wrap; justify-content: center">
            <el-tag v-if="row.saleLocked === 1" type="info" size="small">已禁售</el-tag>
            <el-tag v-if="row.remainDays < 0" type="danger" size="small">已过期</el-tag>
            <el-tag v-else-if="row.remainDays <= 90" type="warning" size="small">剩 {{ row.remainDays }} 天</el-tag>
            <el-tag v-else type="success" size="small">正常 ({{ row.remainDays }}天)</el-tag>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="批次库存" width="100" align="center">
        <template #default="{ row }">
          <strong>{{ row.quantity }}</strong> {{ row.unit }}
        </template>
      </el-table-column>
      <el-table-column v-if="canAdjust || isAdmin" label="操作" width="130" align="center">
        <template #default="{ row }">
          <el-button v-if="canAdjust" link type="primary" @click="openAdjust(row)">盘点调整</el-button>
          <template v-else-if="isAdmin">
            <el-button
              v-if="row.quantity > 0 && row.saleLocked !== 1"
              link
              type="danger"
              @click="openRemove(row)"
            >
              指令下架
            </el-button>
            <span v-else-if="row.saleLocked === 1" style="font-size: 12px; color: #7b8a9b">已禁售</span>
            <span v-else style="font-size: 12px; color: #9aa7b5">已清零</span>
          </template>
        </template>
      </el-table-column>
    </el-table>

    <!-- 药师盘点调整弹窗 -->
    <el-dialog v-model="adjustDialog" title="库存盘点 / 报损调整" width="400px">
      <el-alert
        v-if="currentRow.saleLocked === 1"
        type="info"
        :closable="false"
        style="margin-bottom: 12px"
        title="该批次已被禁售锁定，盘点仅支持核减或报损清零（不可调增）。"
      />
      <el-form label-width="85px">
        <el-form-item label="药品名称"><span>{{ currentRow.medicineName }}</span></el-form-item>
        <el-form-item label="批号"><span>{{ currentRow.batchNo }}</span></el-form-item>
        <el-form-item label="调整后数量">
          <el-input-number
            v-model="adjustQty"
            :min="0"
            :max="currentRow.saleLocked === 1 ? currentRow.quantity : 999999"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustDialog = false">取消</el-button>
        <el-button type="primary" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>

    <!-- 店长指令下架禁售弹窗 -->
    <el-dialog v-model="removeDialog" title="指令下架并立即禁售" width="440px">
      <el-alert
        type="warning"
        :closable="false"
        style="margin-bottom: 14px"
        title="下达后该批次将立即从收银货架屏蔽禁售，并同步派发下架清零任务至药师。"
      />
      <el-form label-width="80px">
        <el-form-item label="目标批次">
          <span>{{ currentRow.medicineName }}（批号 {{ currentRow.batchNo }}）</span>
        </el-form-item>
        <el-form-item label="下架说明">
          <el-input v-model="removeRemark" type="textarea" :rows="2" placeholder="填写下架原因或处理要求" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="removeDialog = false">取消</el-button>
        <el-button type="danger" @click="submitRemove">确认禁售并派单</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const list = ref([])
const keyword = ref('')
const filterMode = ref('ALL')
const adjustDialog = ref(false)
const removeDialog = ref(false)
const currentRow = ref({})
const adjustQty = ref(0)
const removeRemark = ref('')

const currentRole = computed(() => {
  try {
    return JSON.parse(localStorage.getItem('med_user') || '{}').role || ''
  } catch {
    return ''
  }
})
const canAdjust = computed(() => currentRole.value === 'PHARMACIST')
const isAdmin = computed(() => currentRole.value === 'ADMIN')

const filteredList = computed(() => {
  if (filterMode.value === 'NEAR') {
    return list.value.filter((r) => r.quantity > 0 && r.remainDays >= 0 && r.remainDays <= 90)
  }
  if (filterMode.value === 'EXPIRED') {
    return list.value.filter((r) => r.quantity > 0 && r.remainDays < 0)
  }
  if (filterMode.value === 'LOCKED') {
    return list.value.filter((r) => r.saleLocked === 1)
  }
  return list.value
})

const loadList = async () => {
  const res = await request.get('/stock/batches', { params: { keyword: keyword.value } })
  list.value = res.data
}

const openAdjust = (row) => {
  currentRow.value = row
  adjustQty.value = row.quantity
  adjustDialog.value = true
}

const submitAdjust = async () => {
  await request.post('/stock/adjust', { batchId: currentRow.value.id, quantity: adjustQty.value })
  ElMessage.success('库存盘点已更新')
  adjustDialog.value = false
  loadList()
  if (adjustQty.value === 0) {
    window.dispatchEvent(new Event('med-tasks-updated'))
  }
}

const openRemove = (row) => {
  currentRow.value = row
  removeRemark.value = row.remainDays < 0 ? '该批次已过期，请立即下架报损清零' : '问题/临期批次，请下架核查处理'
  removeDialog.value = true
}

const submitRemove = async () => {
  await request.post('/tasks/remove-batch', { batchId: currentRow.value.id, remark: removeRemark.value })
  ElMessage.success('该批次已禁售锁定，并已派发下架任务至药师')
  removeDialog.value = false
  loadList()
}

onMounted(() => {
  loadList()
  window.addEventListener('med-tasks-updated', loadList)
})

onBeforeUnmount(() => {
  window.removeEventListener('med-tasks-updated', loadList)
})
</script>

<style scoped>
.search-group { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
</style>
