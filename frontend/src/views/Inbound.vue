<template>
  <el-card shadow="never">
    <div class="glass-toolbar">
      <div class="glass-toolbar-title">
        <span>采购入库记录</span>
        <span class="glass-toolbar-sub">共 {{ orders.length }} 笔入库单</span>
      </div>
      <el-button type="primary" icon="Plus" @click="openCreate">新建采购入库单</el-button>
    </div>

    <el-table :data="orders" stripe>
      <el-table-column prop="orderNo" label="入库单号" width="180" />
      <el-table-column prop="supplierName" label="供应商" min-width="180" />
      <el-table-column label="经办人" width="135">
        <template #default="{ row }">
          <span>{{ row.operatorName }}</span>
          <el-tag v-if="row.operatorStatus === 0" type="info" size="small" style="margin-left: 5px">已离职</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="入库总金额" width="130" align="right">
        <template #default="{ row }">¥ {{ Number(row.totalAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" show-overflow-tooltip />
      <el-table-column label="入库时间" width="170">
        <template #default="{ row }">{{ String(row.createTime || '').replace('T', ' ').slice(0, 16) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="viewDetail(row)">查看明细</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 明细弹窗 -->
    <el-dialog v-model="detailDialog" :title="`入库单明细 - ${currentOrderNo}`" width="760px">
      <el-table :data="detailItems" size="small" stripe>
        <el-table-column prop="medicineName" label="药品名称" />
        <el-table-column prop="spec" label="规格" width="120" />
        <el-table-column prop="batchNo" label="批号" width="105" />
        <el-table-column prop="expireDate" label="有效期至" width="105" />
        <el-table-column prop="quantity" label="数量" width="70" align="center" />
        <el-table-column label="进价" width="85" align="right">
          <template #default="{ row }">¥{{ Number(row.unitPrice).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="小计" width="95" align="right">
          <template #default="{ row }">¥{{ Number(row.subtotal).toFixed(2) }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 新建入库单弹窗 -->
    <el-dialog v-model="createDialog" title="新建采购入库单" width="920px">
      <el-form :model="form" label-width="80px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="供应商">
              <el-select v-model="form.supplierId" placeholder="请选择供应商" style="width: 100%">
                <el-option v-for="s in suppliers" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="如：日常补货" />
            </el-form-item>
          </el-col>
        </el-row>

        <div style="margin: 8px 0; display: flex; justify-content: space-between; align-items: center">
          <span style="font-weight: 600">入库药品明细</span>
          <el-button size="small" type="success" icon="Plus" @click="addRow">添加一行</el-button>
        </div>

        <el-table :data="form.items" border size="small">
          <el-table-column label="选择药品" min-width="180">
            <template #default="{ row }">
              <el-select v-model="row.medicineId" filterable placeholder="选择药品" style="width: 100%" @change="onMedChange(row)">
                <el-option v-for="m in medicines" :key="m.id" :label="`${m.name} (${m.spec})`" :value="m.id" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="生产批号" width="125">
            <template #default="{ row }"><el-input v-model="row.batchNo" placeholder="批号" /></template>
          </el-table-column>
          <el-table-column label="生产日期" width="145">
            <template #default="{ row }"><el-date-picker v-model="row.manufactureDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="有效期至" width="145">
            <template #default="{ row }"><el-date-picker v-model="row.expireDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="数量" width="95">
            <template #default="{ row }"><el-input-number v-model="row.quantity" :min="1" controls-position="right" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="进价(元)" width="105">
            <template #default="{ row }"><el-input-number v-model="row.unitPrice" :min="0" :precision="2" controls-position="right" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="操作" width="60" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" @click="form.items.splice($index, 1)">删</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">确认入库</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const route = useRoute()
const router = useRouter()

const orders = ref([])
const suppliers = ref([])
const medicines = ref([])
const detailDialog = ref(false)
const detailItems = ref([])
const currentOrderNo = ref('')
const createDialog = ref(false)
const submitting = ref(false)

const form = reactive({ supplierId: null, remark: '', items: [] })

const formatDate = (date) => {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

const getDefaultDates = () => {
  const today = new Date()
  const expire = new Date(today)
  expire.setFullYear(expire.getFullYear() + 2)
  return {
    manufactureDate: formatDate(today),
    expireDate: formatDate(expire)
  }
}

const loadOrders = async () => {
  const res = await request.get('/inbound')
  orders.value = res.data
}

const viewDetail = async (row) => {
  currentOrderNo.value = row.orderNo
  const res = await request.get(`/inbound/${row.id}/items`)
  detailItems.value = res.data
  detailDialog.value = true
}

const openCreate = async (preset = null) => {
  const [supRes, medRes] = await Promise.all([request.get('/suppliers'), request.get('/medicines')])
  suppliers.value = (supRes.data || []).filter((s) => s.status === 1)
  medicines.value = (medRes.data || []).filter((m) => m.status === 1)
  form.supplierId = suppliers.value[0]?.id || null
  form.remark = preset ? '执行补货任务入库' : ''
  form.items = []
  addRow(preset)
  createDialog.value = true
}

const addRow = (preset = null) => {
  const med = preset?.medicineId ? medicines.value.find((m) => m.id === Number(preset.medicineId)) : null
  const { manufactureDate, expireDate } = getDefaultDates()
  form.items.push({
    medicineId: med ? med.id : null,
    batchNo: '',
    manufactureDate,
    expireDate,
    quantity: preset?.suggestQty ? Number(preset.suggestQty) : 20,
    unitPrice: med ? Number(med.purchasePrice) : 10
  })
}

const onMedChange = (row) => {
  const med = medicines.value.find((m) => m.id === row.medicineId)
  if (med) row.unitPrice = Number(med.purchasePrice)
}

const submitCreate = async () => {
  if (submitting.value) return
  if (!form.supplierId || form.items.length === 0) {
    ElMessage.warning('请选择合作中的供应商并填写明细')
    return
  }
  const todayStr = formatDate(new Date())
  for (let i = 0; i < form.items.length; i++) {
    const item = form.items[i]
    const rowNo = i + 1
    if (!item.medicineId) {
      ElMessage.warning(`第 ${rowNo} 行请选择药品`)
      return
    }
    if (!item.batchNo?.trim()) {
      ElMessage.warning(`第 ${rowNo} 行请填写生产批号`)
      return
    }
    if (!item.manufactureDate || !item.expireDate) {
      ElMessage.warning(`第 ${rowNo} 行请选择生产日期和有效期`)
      return
    }
    if (item.expireDate < item.manufactureDate) {
      ElMessage.warning(`第 ${rowNo} 行有效期不能早于生产日期`)
      return
    }
    if (item.expireDate < todayStr) {
      ElMessage.warning(`第 ${rowNo} 行药品已过有效期，禁止采购入库`)
      return
    }
    if (!item.quantity || item.quantity <= 0) {
      ElMessage.warning(`第 ${rowNo} 行入库数量必须大于 0`)
      return
    }
    if (item.unitPrice == null || item.unitPrice < 0) {
      ElMessage.warning(`第 ${rowNo} 行进货单价不能为负数`)
      return
    }
  }
  submitting.value = true
  try {
    await request.post('/inbound', form)
    ElMessage.success('采购入库成功，库存与相关补货任务已同步更新')
    createDialog.value = false
    loadOrders()
    window.dispatchEvent(new Event('med-tasks-updated'))
  } finally {
    submitting.value = false
  }
}

const checkPresetFromQuery = async () => {
  if (route.query.medicineId) {
    await openCreate({
      medicineId: route.query.medicineId,
      suggestQty: route.query.suggestQty || 20
    })
    router.replace({ path: '/inbound' })
  }
}

watch(
  () => route.query.t,
  () => {
    if (route.query.medicineId) {
      checkPresetFromQuery()
    }
  }
)

onMounted(async () => {
  await loadOrders()
  await checkPresetFromQuery()
})
</script>

<style scoped>
.toolbar { display: flex; justify-content: space-between; align-items: center; }
</style>
