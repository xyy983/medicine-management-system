<template>
  <div class="medicines-page">
    <!-- 顶部液态玻璃工具栏 -->
    <el-card shadow="never" class="toolbar-card">
      <div class="glass-toolbar" style="margin-bottom: 0">
        <div class="search-group">
          <el-input
            v-model="keyword"
            placeholder="搜索药品名称或编码"
            prefix-icon="Search"
            clearable
            style="width: 240px"
            @keyup.enter="loadList"
          />
          <el-select
            v-model="categoryId"
            placeholder="全部分类"
            clearable
            style="width: 165px"
            @change="loadList"
          >
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-button type="primary" @click="loadList">查询</el-button>
        </div>

        <div class="right-actions">
          <el-radio-group v-model="viewMode" size="small">
            <el-radio-button value="table">列表视图</el-radio-button>
            <el-radio-button value="grid">卡片视图</el-radio-button>
          </el-radio-group>
          <el-button type="success" icon="Plus" @click="openDialog()">新增药品</el-button>
        </div>
      </div>
    </el-card>

    <!-- 紧凑卡片视图 -->
    <div v-if="viewMode === 'grid'" class="med-catalog-grid">
      <div v-for="row in list" :key="row.id" class="med-product-card">
        <div class="med-body">
          <div class="med-top-tags">
            <span class="media-cat-pill">{{ row.categoryName || '药品' }}</span>
            <div style="display: inline-flex; gap: 4px; align-items: center">
              <el-tag v-if="row.status === 0" type="info" size="small">停售</el-tag>
              <el-tag
                :type="row.isPrescription === 1 ? 'danger' : 'success'"
                size="small"
              >
                {{ row.isPrescription === 1 ? 'Rx 处方' : 'OTC' }}
              </el-tag>
            </div>
          </div>
          <div class="med-head">
            <h3 class="med-title" :title="row.name">{{ row.name }}</h3>
          </div>
          <div class="med-spec">{{ row.spec }} · {{ row.manufacturer }}</div>

          <div class="med-metrics">
            <div class="med-price tabular-nums">
              <span class="yen">¥</span>{{ Number(row.retailPrice).toFixed(2) }}
              <span class="per-unit">/{{ row.unit }}</span>
            </div>
            <span class="med-code tabular-nums">{{ row.code }}</span>
          </div>

          <div class="med-actions">
            <span class="stock-indicator" :class="{ low: row.totalStock < row.minStock }">
              <span class="ind-dot"></span>
              库存 {{ row.totalStock }} {{ row.unit }}
            </span>
            <div class="action-links">
              <el-button link type="primary" size="small" @click="openDialog(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="handleDelete(row.id)">删除</el-button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 表格视图 -->
    <el-card v-else shadow="never">
      <el-table :data="list" stripe>
        <el-table-column label="药品" min-width="210">
          <template #default="{ row }">
            <div>
              <div class="cell-med-name">{{ row.name }}</div>
              <div class="cell-med-code tabular-nums">{{ row.code }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column prop="spec" label="规格" width="140" />
        <el-table-column prop="manufacturer" label="生产厂家" min-width="160" show-overflow-tooltip />
        <el-table-column label="类型" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.isPrescription === 1 ? 'danger' : 'success'" size="small">
              {{ row.isPrescription === 1 ? '处方药' : 'OTC' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="零售价" width="95" align="right">
          <template #default="{ row }">
            <strong>¥ {{ Number(row.retailPrice).toFixed(2) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="有效库存" width="105" align="center">
          <template #default="{ row }">
            <el-tag :type="row.totalStock < row.minStock ? 'danger' : 'info'">
              {{ row.totalStock }} {{ row.unit }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="销售状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '在售' : '停售' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑药品信息' : '新增药品档案'" width="580px">
      <el-form :model="form" label-width="95px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="药品编码"><el-input v-model="form.code" placeholder="如 MED-1011" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="药品名称"><el-input v-model="form.name" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属分类">
              <el-select v-model="form.categoryId" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格"><el-input v-model="form.spec" placeholder="如 0.25g*24粒/盒" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计价单位"><el-input v-model="form.unit" placeholder="盒/瓶/袋" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否处方药">
              <el-radio-group v-model="form.isPrescription">
                <el-radio :value="0">非处方(OTC)</el-radio>
                <el-radio :value="1">处方药(Rx)</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="参考进价"><el-input-number v-model="form.purchasePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="建议零售价"><el-input-number v-model="form.retailPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预警下限"><el-input-number v-model="form.minStock" :min="0" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批准文号"><el-input v-model="form.approvalNo" placeholder="国药准字..." /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生产厂家"><el-input v-model="form.manufacturer" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="销售状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">在售</el-radio>
                <el-radio :value="0">停售</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const list = ref([])
const categories = ref([])
const keyword = ref('')
const categoryId = ref(null)
const viewMode = ref('table')
const dialogVisible = ref(false)

const defaultForm = () => ({
  id: null, code: '', name: '', categoryId: null, spec: '', unit: '盒',
  manufacturer: '', approvalNo: '', isPrescription: 0, purchasePrice: 10, retailPrice: 15, minStock: 20, status: 1
})
const form = reactive(defaultForm())

const loadCategories = async () => {
  const res = await request.get('/categories')
  categories.value = res.data
}

const loadList = async () => {
  const res = await request.get('/medicines', { params: { keyword: keyword.value, categoryId: categoryId.value } })
  list.value = res.data
}

const openDialog = (row = null) => {
  Object.assign(form, row ? { ...row } : defaultForm())
  dialogVisible.value = true
}

const handleSave = async () => {
  if (!form.code?.trim() || !form.name?.trim()) {
    ElMessage.warning('请填写药品编码和药品名称')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择所属分类')
    return
  }
  if (!form.spec?.trim() || !form.manufacturer?.trim()) {
    ElMessage.warning('请填写药品规格和生产厂家')
    return
  }
  await request.post('/medicines', form)
  ElMessage.success('保存成功')
  dialogVisible.value = false
  loadList()
}

const handleDelete = async (id) => {
  await ElMessageBox.confirm('确定删除该药品档案吗？', '提示', { type: 'warning' })
  await request.delete(`/medicines/${id}`)
  ElMessage.success('已删除')
  loadList()
}

onMounted(() => {
  loadCategories()
  loadList()
})
</script>

<style scoped>
.medicines-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.search-group,
.right-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.med-catalog-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(256px, 1fr));
  gap: 16px;
}

.med-product-card {
  position: relative;
  display: flex;
  flex-direction: column;
  border-radius: 10px;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.med-product-card:hover {
  border-color: #b3cecc;
  box-shadow: 0 4px 12px rgba(30, 41, 59, 0.06);
}

.med-top-tags {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 2px;
}

.media-cat-pill {
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 11.5px;
  font-weight: 500;
  color: #475569;
  background: #f1f5f9;
}

.med-body {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.med-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 8px;
}

.med-title {
  margin: 0;
  font-size: 15.5px;
  font-weight: 700;
  color: #0a1428;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.med-code {
  font-size: 11px;
  font-weight: 600;
  color: #64748b;
  flex-shrink: 0;
}

.med-spec {
  font-size: 12px;
  color: #52627a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.med-metrics {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 4px;
}

.med-price {
  font-size: 20px;
  font-weight: 600;
  color: #346b67;
  letter-spacing: -0.3px;
}

.yen {
  font-size: 13px;
  margin-right: 1px;
}

.per-unit {
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
}

.med-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
  padding-top: 10px;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
}

.stock-indicator {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 500;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.stock-indicator .ind-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #22c55e;
}

.stock-indicator.low {
  color: #dc2626;
}

.stock-indicator.low .ind-dot {
  background: #ef4444;
}

.action-links {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.table-med-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cell-med-name {
  font-weight: 700;
  color: #0a1428;
  line-height: 1.25;
}

.cell-med-code {
  font-size: 11.5px;
  color: #64748b;
}
</style>
