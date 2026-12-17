<template>
  <div class="pos-top-grid">
    <!-- 左侧：可售药品点选货架 -->
    <el-card shadow="never" class="pos-panel">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center; gap: 12px">
          <div>
            <span>可售药品货架</span>
            <span class="glass-toolbar-sub" style="margin-left: 8px">点击药品加入收银单 · 近效期优先</span>
          </div>
          <div style="display: flex; align-items: center; gap: 8px">
            <el-input
              v-model="keyword"
              placeholder="搜索药品名称/批号"
              prefix-icon="Search"
              clearable
              style="width: 200px"
              @input="onKeywordInput"
            />
            <el-button size="default" type="warning" plain @click="openShortageDialog">
              上报缺货
            </el-button>
          </div>
        </div>
      </template>

      <div v-if="batches.length" class="pos-shelf-grid">
        <div
          v-for="row in batches"
          :key="row.id"
          class="pos-item-card"
          @click="addToCart(row)"
        >
          <div class="pos-info">
            <div class="pos-head">
              <div class="pos-name" :title="row.medicineName">{{ row.medicineName }}</div>
              <el-tag
                :type="row.isPrescription === 1 ? 'danger' : 'success'"
                size="small"
              >
                {{ row.isPrescription === 1 ? '处方' : 'OTC' }}
              </el-tag>
            </div>
            <div class="pos-meta tabular-nums">{{ row.spec }} · 批号 {{ row.batchNo }}</div>
            <div class="pos-meta tabular-nums">效期至 {{ row.expireDate }}</div>
            <div class="pos-bottom">
              <span class="pos-price tabular-nums">¥{{ Number(row.retailPrice).toFixed(2) }}</span>
              <span class="pos-qty tabular-nums">余 {{ row.quantity }}</span>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无可售药品批次" :image-size="64" />
    </el-card>

    <!-- 右侧：等高悬浮液态玻璃收银台 -->
    <el-card shadow="never" class="pos-panel pos-checkout-panel">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>当前销售开单</span>
          <el-tag type="primary" size="small">{{ cart.length }} 种药品</el-tag>
        </div>
      </template>

      <div class="checkout-inner">
        <el-form label-width="72px" size="small" class="checkout-form">
          <el-form-item label="顾客姓名">
            <el-input v-model="checkout.customerName" placeholder="默认：零售顾客" />
          </el-form-item>
          <el-form-item :label="hasPrescriptionInCart ? '处方备注*' : '处方备注'" style="margin-bottom: 12px">
            <el-input
              v-model="checkout.prescriptionNote"
              :placeholder="hasPrescriptionInCart ? '含处方药(Rx)，请务必登记处方信息' : '处方药请登记处方信息'"
            />
          </el-form-item>
        </el-form>

        <div class="cart-area">
          <div v-if="cart.length" class="cart-list">
            <div v-for="(item, index) in cart" :key="item.batchId" class="cart-row">
              <div class="cart-info">
                <div class="cart-name">
                  {{ item.medicineName }}
                  <el-tag v-if="item.isPrescription === 1" type="danger" size="small" style="margin-left: 4px">处方</el-tag>
                </div>
                <div class="cart-sub tabular-nums">批号 {{ item.batchNo }} · ¥{{ item.retailPrice.toFixed(2) }}</div>
              </div>
              <el-input-number v-model="item.quantity" :min="1" :max="item.maxQty" size="small" style="width: 88px" />
              <div class="cart-sub-price tabular-nums">¥{{ (item.retailPrice * item.quantity).toFixed(2) }}</div>
              <el-button link type="danger" @click="cart.splice(index, 1)">删</el-button>
            </div>
          </div>
          <div v-else class="cart-empty">
            <el-empty description="点击左侧药盒加入收银单" :image-size="56" />
          </div>
        </div>

        <div class="checkout-footer">
          <div class="total-price">应收合计<span>¥ {{ totalAmount.toFixed(2) }}</span></div>
          <el-button type="success" size="large" :loading="submitting" :disabled="cart.length === 0" @click="submitSale">
            确认收款出库
          </el-button>
        </div>
      </div>
    </el-card>
  </div>

  <!-- 历史销售单列表 -->
  <el-card shadow="never" style="margin-top: 16px">
    <template #header><span style="font-weight: 700">近期销售记录</span></template>
    <el-table :data="orders" stripe size="small">
      <el-table-column prop="orderNo" label="销售单号" width="210" />
      <el-table-column prop="customerName" label="顾客/患者" width="110" />
      <el-table-column prop="prescriptionNote" label="处方备注" show-overflow-tooltip />
      <el-table-column label="收银员" width="135">
        <template #default="{ row }">
          <span>{{ row.operatorName }}</span>
          <el-tag v-if="row.operatorStatus === 0" type="info" size="small" style="margin-left: 5px">已离职</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="实收金额" width="120" align="right">
        <template #default="{ row }"><strong>¥ {{ Number(row.totalAmount).toFixed(2) }}</strong></template>
      </el-table-column>
      <el-table-column label="销售时间" width="165">
        <template #default="{ row }">{{ String(row.createTime || '').replace('T', ' ').slice(0, 16) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="viewDetail(row)">明细</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-dialog v-model="detailDialog" :title="`销售单明细 - ${currentOrderNo}`" width="700px">
    <el-table :data="detailItems" size="small" stripe>
      <el-table-column prop="medicineName" label="药品名称" />
      <el-table-column prop="spec" label="规格" width="120" />
      <el-table-column prop="batchNo" label="批号" width="105" />
      <el-table-column prop="quantity" label="数量" width="70" align="center" />
      <el-table-column label="单价" width="85" align="right">
        <template #default="{ row }">¥{{ Number(row.unitPrice).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="小计" width="95" align="right">
        <template #default="{ row }">¥{{ Number(row.subtotal).toFixed(2) }}</template>
      </el-table-column>
    </el-table>
  </el-dialog>

  <!-- 收银员一线缺货/售罄上报弹窗（支持搜索全部在售药品，含0库存售罄品） -->
  <el-dialog v-model="shortageDialog" title="前台药品缺货 / 售罄上报" width="460px">
    <el-form label-width="80px">
      <el-form-item label="缺货药品">
        <el-select
          v-model="shortageForm.medicineId"
          filterable
          placeholder="搜索药品名称或编码（含已售罄药品）"
          style="width: 100%"
        >
          <el-option
            v-for="m in allMedicines"
            :key="m.id"
            :label="`${m.name}（${m.spec}）`"
            :value="m.id"
          >
            <div style="display: flex; justify-content: space-between; align-items: center; gap: 10px">
              <span>{{ m.name }} <small style="color: #7b8a9b">{{ m.spec }}</small></span>
              <el-tag v-if="m.totalStock <= 0" type="danger" size="small">已售罄</el-tag>
              <el-tag v-else-if="m.totalStock < m.minStock" type="warning" size="small">余 {{ m.totalStock }}</el-tag>
              <span v-else style="font-size: 12px; color: #7b8a9b">余 {{ m.totalStock }}</span>
            </div>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="补充说明">
        <el-input
          v-model="shortageForm.remark"
          type="textarea"
          :rows="2"
          placeholder="如：顾客询问较多，前台已无现货"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="shortageDialog = false">取消</el-button>
      <el-button type="primary" @click="submitShortage">提交报缺</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'

const keyword = ref('')
const batches = ref([])
const cart = ref([])
const orders = ref([])
const checkout = reactive({ customerName: '', prescriptionNote: '' })
const detailDialog = ref(false)
const detailItems = ref([])
const currentOrderNo = ref('')
const shortageDialog = ref(false)
const allMedicines = ref([])
const shortageForm = reactive({ medicineId: null, remark: '' })
const submitting = ref(false)
let searchTimer = null

const totalAmount = computed(() => cart.value.reduce((sum, item) => sum + item.retailPrice * item.quantity, 0))
const hasPrescriptionInCart = computed(() => cart.value.some((item) => item.isPrescription === 1))

const onKeywordInput = () => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    loadBatches()
  }, 260)
}

const loadBatches = async () => {
  const res = await request.get('/stock/batches', { params: { keyword: keyword.value, onlyAvailable: 1 } })
  batches.value = res.data
}

const loadOrders = async () => {
  const res = await request.get('/outbound')
  orders.value = res.data
}

const addToCart = (row) => {
  const existing = cart.value.find((c) => c.batchId === row.id)
  if (existing) {
    if (existing.quantity < existing.maxQty) existing.quantity++
    else ElMessage.warning('已达到该批次最大可用库存')
    return
  }
  cart.value.push({
    batchId: row.id,
    medicineName: row.medicineName,
    batchNo: row.batchNo,
    isPrescription: row.isPrescription,
    retailPrice: Number(row.retailPrice),
    quantity: 1,
    maxQty: row.quantity
  })
}

const openShortageDialog = async () => {
  const res = await request.get('/medicines')
  // 按库存升序排列，已售罄与低库存药品自动排在最前面
  allMedicines.value = (res.data || [])
    .filter((m) => m.status === 1)
    .sort((a, b) => (a.totalStock || 0) - (b.totalStock || 0))
  shortageForm.medicineId = allMedicines.value.find((m) => (m.totalStock || 0) <= 0)?.id || null
  shortageForm.remark = ''
  shortageDialog.value = true
}

const submitShortage = async () => {
  if (!shortageForm.medicineId) {
    ElMessage.warning('请选择需要报缺的药品')
    return
  }
  await request.post('/tasks/shortage', {
    medicineId: shortageForm.medicineId,
    remark: shortageForm.remark
  })
  ElMessage.success('缺货信息已上报至药师与店长')
  shortageDialog.value = false
}

const submitSale = async () => {
  if (submitting.value) return
  if (hasPrescriptionInCart.value && !checkout.prescriptionNote.trim()) {
    ElMessage.warning('收银单包含处方药(Rx)，请先在【处方备注】中登记处方信息')
    return
  }
  submitting.value = true
  try {
    await request.post('/outbound', {
      customerName: checkout.customerName,
      prescriptionNote: checkout.prescriptionNote,
      items: cart.value.map((c) => ({ batchId: c.batchId, quantity: c.quantity }))
    })
    ElMessage.success('收款出库成功！')
    cart.value = []
    checkout.customerName = ''
    checkout.prescriptionNote = ''
    loadBatches()
    loadOrders()
  } catch {
    // 若命中店长刚下发的禁售锁定或库存变动，自动刷新货架与提示
    loadBatches()
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => {
  if (searchTimer) clearTimeout(searchTimer)
})

const viewDetail = async (row) => {
  currentOrderNo.value = row.orderNo
  const res = await request.get(`/outbound/${row.id}/items`)
  detailItems.value = res.data
  detailDialog.value = true
}

onMounted(() => {
  loadBatches()
  loadOrders()
})
</script>

<style scoped>
.pos-top-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.48fr) minmax(360px, 1fr);
  gap: 16px;
  align-items: stretch;
}

.pos-panel {
  height: 540px;
  display: flex;
  flex-direction: column;
}

.pos-panel :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.pos-shelf-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  grid-auto-rows: max-content;
  gap: 12px;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 2px 4px 6px 2px;
  align-content: start;
}

.pos-item-card {
  display: flex;
  flex-direction: column;
  border-radius: 8px;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.pos-item-card:hover {
  border-color: #346b67;
  box-shadow: 0 4px 10px rgba(52, 107, 103, 0.09);
}

.checkout-inner {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.cart-area {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
}

.cart-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

@media (max-width: 1120px) {
  .pos-top-grid { grid-template-columns: 1fr; }
  .pos-panel { height: auto; }
  .pos-shelf-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); max-height: 460px; }
}

.pos-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 2px;
}

.pos-info {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.pos-name {
  font-size: 13.5px;
  font-weight: 700;
  color: #0a1428;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pos-meta {
  font-size: 11px;
  color: #52627a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pos-bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 6px;
}

.pos-price {
  font-size: 15.5px;
  font-weight: 600;
  color: #346b67;
}

.pos-qty {
  font-size: 11.5px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(10, 20, 40, 0.07);
  color: #334155;
}

.cart-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 290px;
  overflow-y: auto;
  padding-right: 4px;
}

.cart-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.cart-info {
  flex: 1;
  min-width: 0;
}

.cart-name {
  font-size: 13px;
  font-weight: 700;
  color: #0a1428;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cart-sub {
  font-size: 11px;
  color: #52627a;
}

.cart-sub-price {
  font-size: 13.5px;
  font-weight: 800;
  color: #0a1428;
  min-width: 58px;
  text-align: right;
}

.checkout-footer {
  margin-top: 16px;
  padding: 12px 14px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.total-price {
  font-size: 14px;
  font-weight: 600;
  color: #334155;
}

.total-price span {
  font-size: 24px;
  font-weight: 600;
  color: #c04848;
  font-variant-numeric: tabular-nums;
  margin-left: 4px;
}
</style>
