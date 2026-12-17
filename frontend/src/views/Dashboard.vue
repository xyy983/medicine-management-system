<template>
  <div ref="dashboardRef" class="dashboard-editorial">
    <!-- 顶部 4 张极简指标卡（随滚动轻微收敛退让焦点） -->
    <section class="kpi-grid" :style="kpiScrollStyle">
      <div class="stat-tile is-clickable" @click="goUsers">
        <div class="stat-label">在售药品 / 在职团队</div>
        <div class="stat-value tabular-nums">
          {{ summary.totalMedicines || 0 }}<span class="stat-unit">种</span>
          <span class="stat-sep">·</span>
          {{ summary.staffStats?.total || 0 }}<span class="stat-unit">人</span>
        </div>
        <div class="stat-foot">
          <span class="tabular-nums">
            店长 {{ summary.staffStats?.admin || 0 }} · 药师 {{ summary.staffStats?.pharmacist || 0 }} · 收银 {{ summary.staffStats?.cashier || 0 }}
          </span>
          <span class="stat-link primary">管团队 →</span>
        </div>
      </div>

      <div class="stat-tile">
        <div class="stat-label">今日销售额</div>
        <div class="stat-value primary tabular-nums">
          <span class="stat-currency">¥</span>{{ Number(summary.todaySalesAmount || 0).toFixed(2) }}
        </div>
        <div class="stat-foot">
          <span>有效总库存 {{ summary.totalStockUnits || 0 }} 件</span>
          <strong class="tabular-nums">{{ summary.todayOrderCount || 0 }} 笔</strong>
        </div>
      </div>

      <div class="stat-tile is-clickable" @click="goStock">
        <div class="stat-label">低库存预警</div>
        <div class="stat-value warning tabular-nums">
          {{ summary.lowStockCount || 0 }}<span class="stat-unit">种</span>
        </div>
        <div class="stat-foot">
          <span>低于安全下限</span>
          <span class="stat-link warn">查看批次 →</span>
        </div>
      </div>

      <div class="stat-tile is-clickable" @click="goStock">
        <div class="stat-label">效期预警 / 待办督办</div>
        <div class="stat-value danger tabular-nums">
          {{ summary.nearExpiryCount || 0 }}<span class="stat-sep">/</span>{{ summary.expiredCount || 0 }}<span class="stat-unit">批</span>
        </div>
        <div class="stat-foot">
          <span>待药师处理 {{ summary.pendingTaskCount || 0 }} 项</span>
          <span class="stat-link danger">核查批次 →</span>
        </div>
      </div>
    </section>

    <!-- 中部：趋势图 + 极简横线热销榜 -->
    <section class="mid-grid">
      <el-card shadow="never" class="panel-card full-h">
        <template #header>
          <div class="card-head">
            <span class="card-title">近期销售趋势（元）</span>
            <span class="card-hint">按成交日期统计</span>
          </div>
        </template>
        <div v-if="hasTrendData" ref="trendChartRef" class="trend-chart-box"></div>
        <div v-else class="chart-empty">
          <el-empty description="暂无销售趋势数据" :image-size="64" />
        </div>
      </el-card>

      <el-card shadow="never" class="panel-card full-h">
        <template #header>
          <div class="card-head">
            <span class="card-title">热销药品 TOP 5</span>
            <span class="card-hint">按销量排序</span>
          </div>
        </template>

        <div v-if="(summary.topMedicines || []).length" class="editorial-list">
          <div
            v-for="(item, idx) in summary.topMedicines"
            :key="item.medicineName"
            class="rank-row"
          >
            <span class="rank-no tabular-nums" :class="{ top: idx === 0 }">
              {{ String(idx + 1).padStart(2, '0') }}
            </span>
            <div class="rank-main">
              <div class="rank-name" :title="item.medicineName">{{ item.medicineName }}</div>
              <div class="rank-qty tabular-nums">累计售出 {{ item.totalQty }} {{ item.unit || '件' }}</div>
            </div>
            <div class="rank-right">
              <div class="rank-amount tabular-nums">¥ {{ Number(item.totalSales).toFixed(2) }}</div>
              <div class="rank-track">
                <div
                  class="rank-fill"
                  :style="{ width: `${rankPercent(item.totalSales)}%` }"
                ></div>
              </div>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无销售记录" :image-size="60" />
      </el-card>
    </section>

    <!-- 底部：双预警操作区（支持直接派单补货 / 指令下架禁售 + 滚动联动动画） -->
    <section ref="bottomGridRef" class="bottom-grid">
      <el-card shadow="never" class="panel-card scroll-panel" :style="bottomCardStyle(0)">
        <template #header>
          <div class="card-head">
            <span class="card-title">低库存补货预警</span>
            <span class="head-count warn tabular-nums">{{ (summary.lowStockList || []).length }} 项待补</span>
          </div>
        </template>

        <div v-if="(summary.lowStockList || []).length" class="editorial-list alert-scroll">
          <div v-for="row in summary.lowStockList" :key="row.id" class="alert-row">
            <div class="alert-top">
              <div class="alert-title-line">
                <span class="alert-name">{{ row.name }}</span>
                <span class="alert-code tabular-nums">{{ row.code }}</span>
              </div>
              <div class="alert-action-wrap">
                <el-tag v-if="hasPendingRestock(row.id)" type="info" size="small">已派单</el-tag>
                <el-button link type="primary" size="small" @click="openRestockDialog(row)">
                  {{ hasPendingRestock(row.id) ? '更新指令' : '派单补货' }}
                </el-button>
              </div>
            </div>
            <div class="stock-bar-wrap">
              <div class="stock-track">
                <div class="stock-fill" :style="stockFillStyle(row)"></div>
              </div>
              <span class="stock-ratio tabular-nums">
                <strong>{{ row.totalStock }}</strong> / {{ row.minStock }}
              </span>
            </div>
          </div>
        </div>
        <el-empty v-else description="库存充足，暂无低库存预警" :image-size="56" />
      </el-card>

      <el-card shadow="never" class="panel-card scroll-panel" :style="bottomCardStyle(1)">
        <template #header>
          <div class="card-head">
            <span class="card-title">近效期 / 已过期批次提醒</span>
            <span class="head-count danger tabular-nums">{{ expiryAlerts.length }} 批重点关注</span>
          </div>
        </template>

        <div v-if="expiryAlerts.length" class="editorial-list alert-scroll">
          <div
            v-for="row in expiryAlerts"
            :key="row.id"
            class="alert-row"
          >
            <div class="alert-top">
              <div class="alert-title-line">
                <span class="alert-name">{{ row.medicineName }}</span>
                <el-tag v-if="row.saleLocked === 1" type="info" size="small">已禁售</el-tag>
                <el-tag v-if="row.remainDays < 0" type="danger" size="small">已过期</el-tag>
                <el-tag v-else type="warning" size="small">剩 {{ row.remainDays }} 天</el-tag>
              </div>
              <div class="alert-action-wrap">
                <el-tag v-if="hasPendingRemove(row.id)" type="warning" size="small">待清零</el-tag>
                <el-button
                  v-else
                  link
                  type="danger"
                  size="small"
                  @click="openRemoveDialog(row)"
                >
                  指令下架
                </el-button>
              </div>
            </div>
            <div class="alert-meta tabular-nums">
              <span>批号 {{ row.batchNo }} · 余 {{ row.quantity }} {{ row.unit }}</span>
              <span>有效期至 {{ row.expireDate }}</span>
            </div>
          </div>
        </div>
        <el-empty v-else description="所有批次效期状态健康" :image-size="56" />
      </el-card>
    </section>

    <!-- 督办与协同任务进度（店长派单 + 收银报缺 -> 药师处理闭环追踪） -->
    <section v-if="(summary.alertTasks || []).length">
      <el-card shadow="never" class="panel-card">
        <template #header>
          <div class="card-head">
            <span class="card-title">预警督办与协作进度</span>
            <div style="display: flex; align-items: center; gap: 10px">
              <span class="card-hint">店长派单与收银报缺自动流转至药师岗位池（换人无缝继承）</span>
              <el-button
                v-if="(summary.alertTasks || []).length > 8"
                link
                type="primary"
                size="small"
                @click="showAllTasks = !showAllTasks"
              >
                {{ showAllTasks ? '收起' : `查看全部 (${summary.alertTasks.length})` }}
              </el-button>
            </div>
          </div>
        </template>
        <el-table :data="visibleAlertTasks" size="small" stripe>
          <el-table-column label="类型" width="120">
            <template #default="{ row }">
              <el-tag
                :type="row.taskType === 'REMOVE_BATCH' ? 'danger' : row.taskType === 'SHORTAGE_REPORT' ? 'warning' : 'primary'"
                size="small"
              >
                {{ taskTypeLabel(row.taskType) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="关联药品 / 批号" min-width="200">
            <template #default="{ row }">
              <strong>{{ row.medicineName }}</strong>
              <span v-if="row.batchNo" class="task-sub-code tabular-nums">（批号 {{ row.batchNo }}）</span>
              <span v-else-if="row.suggestQty" class="task-sub-code tabular-nums">（建议补 {{ row.suggestQty }} {{ row.unit }}）</span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="指令 / 报缺说明" min-width="180" show-overflow-tooltip />
          <el-table-column label="发起人" width="120">
            <template #default="{ row }">
              <span>{{ row.creatorName }}</span>
              <el-tag v-if="row.creatorStatus === 0" type="info" size="small" style="margin-left: 4px">已离职</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="95" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 'DONE' ? 'success' : 'warning'" size="small">
                {{ row.status === 'DONE' ? '已完成' : '待处理' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="执行情况" min-width="190" show-overflow-tooltip>
            <template #default="{ row }">
              <template v-if="row.status === 'DONE'">
                <span>{{ row.handlerName }}</span>
                <el-tag v-if="row.handlerStatus === 0" type="info" size="small" style="margin: 0 4px">已离职</el-tag>
                <span class="task-sub-code"> · {{ row.handleNote || '已处理' }}</span>
              </template>
              <span v-else class="task-sub-code">待药师岗位处理</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </section>

    <!-- 派单补货弹窗 -->
    <el-dialog v-model="restockDialog" title="派发补货指令至药师" width="430px">
      <el-form label-width="86px">
        <el-form-item label="补货药品">
          <strong>{{ restockForm.medicineName }}</strong>
        </el-form-item>
        <el-form-item label="建议补货量">
          <el-input-number v-model="restockForm.suggestQty" :min="1" :max="9999" style="width: 100%" />
        </el-form-item>
        <el-form-item label="指令说明">
          <el-input v-model="restockForm.remark" type="textarea" :rows="2" placeholder="如：周末前补足安全库存" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="restockDialog = false">取消</el-button>
        <el-button type="primary" :loading="submittingTask" @click="submitRestock">确认派单</el-button>
      </template>
    </el-dialog>

    <!-- 指令下架禁售弹窗 -->
    <el-dialog v-model="removeDialog" title="指令下架并立即禁售" width="440px">
      <el-alert
        type="warning"
        :closable="false"
        style="margin-bottom: 14px"
        title="确认后该批次将立即从收银货架禁售屏蔽，并自动派发下架清零任务给药师。"
      />
      <el-form label-width="82px">
        <el-form-item label="问题批次">
          <span>{{ removeForm.medicineName }}（批号 {{ removeForm.batchNo }}）</span>
        </el-form-item>
        <el-form-item label="处置说明">
          <el-input v-model="removeForm.remark" type="textarea" :rows="2" placeholder="如：已过期，请立即下架隔离并做报损清零" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="removeDialog = false">取消</el-button>
        <el-button type="danger" :loading="submittingTask" @click="submitRemove">确认禁售并派单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import request from '../api/request'

const router = useRouter()
const summary = ref({})
const dashboardRef = ref(null)
const bottomGridRef = ref(null)
const trendChartRef = ref(null)

const restockDialog = ref(false)
const restockForm = reactive({ medicineId: null, medicineName: '', suggestQty: 30, remark: '' })

const removeDialog = ref(false)
const removeForm = reactive({ batchId: null, medicineName: '', batchNo: '', remark: '' })
const showAllTasks = ref(false)
const submittingTask = ref(false)

const visibleAlertTasks = computed(() => {
  const tasks = summary.value.alertTasks || []
  return showAllTasks.value ? tasks : tasks.slice(0, 8)
})

let chartInstance = null
let scrollContainer = null
let scrollRaf = 0

const kpiRetreat = ref(0)
const bottomReveal = ref(1)
const reducedMotion =
  typeof window !== 'undefined' &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches

const hasTrendData = computed(() => (summary.value.salesTrend || []).length > 0)

const expiryAlerts = computed(() => {
  return [...(summary.value.expiredList || []), ...(summary.value.nearExpiryList || [])]
})

const pendingRestockMedIds = computed(() => {
  const set = new Set()
  for (const t of summary.value.alertTasks || []) {
    if (t.status === 'PENDING' && (t.taskType === 'RESTOCK' || t.taskType === 'SHORTAGE_REPORT')) {
      set.add(t.medicineId)
    }
  }
  return set
})

const pendingRemoveBatchIds = computed(() => {
  const set = new Set()
  for (const t of summary.value.alertTasks || []) {
    if (t.status === 'PENDING' && t.taskType === 'REMOVE_BATCH' && t.batchId) {
      set.add(t.batchId)
    }
  }
  return set
})

const hasPendingRestock = (medicineId) => pendingRestockMedIds.value.has(medicineId)
const hasPendingRemove = (batchId) => pendingRemoveBatchIds.value.has(batchId)

const taskTypeLabel = (type) => {
  const map = { RESTOCK: '补货指令', REMOVE_BATCH: '下架禁售', SHORTAGE_REPORT: '收银报缺' }
  return map[type] || type
}

const maxTopSales = computed(() => {
  const list = summary.value.topMedicines || []
  return Math.max(...list.map((i) => Number(i.totalSales || 0)), 1)
})

const rankPercent = (val) => Math.max(14, Math.round((Number(val || 0) / maxTopSales.value) * 100))

const kpiScrollStyle = computed(() => {
  if (reducedMotion || kpiRetreat.value <= 0.01) return {}
  const t = kpiRetreat.value
  const y = Math.round(-t * 10)
  return {
    transform: y !== 0 ? `translateY(${y}px)` : undefined,
    opacity: (1 - t * 0.24).toFixed(3)
  }
})

const bottomCardStyle = (colIndex) => {
  if (reducedMotion) return {}
  const raw = Math.min(1, Math.max(0, (bottomReveal.value - colIndex * 0.08) / (1 - colIndex * 0.08)))
  if (raw >= 0.99) return {}
  const eased = 1 - Math.pow(1 - raw, 2.2)
  const y = Math.round((1 - eased) * 24)
  if (y === 0) return {}
  return {
    transform: `translateY(${y}px)`,
    opacity: (0.38 + eased * 0.62).toFixed(3)
  }
}

const stockFillStyle = (row) => {
  const pct = Math.min(100, Math.round((row.totalStock / Math.max(row.minStock, 1)) * 100))
  const scale = reducedMotion ? 1 : 0.15 + bottomReveal.value * 0.85
  return {
    width: `${pct}%`,
    transform: `scaleX(${scale.toFixed(3)})`
  }
}

const computeScrollEffects = () => {
  scrollRaf = 0
  if (reducedMotion || !scrollContainer) return

  const scrollTop = scrollContainer.scrollTop
  kpiRetreat.value = Math.min(1, Math.max(0, scrollTop / 240))

  if (bottomGridRef.value) {
    const cRect = scrollContainer.getBoundingClientRect()
    const bRect = bottomGridRef.value.getBoundingClientRect()
    const visiblePx = cRect.bottom - bRect.top
    const span = Math.min(280, Math.max(160, bRect.height * 0.85))
    bottomReveal.value = Math.min(1, Math.max(0, visiblePx / span))
  }
}

const onScroll = () => {
  if (!scrollRaf) {
    scrollRaf = requestAnimationFrame(computeScrollEffects)
  }
}

const goStock = () => router.push('/stock')
const goUsers = () => router.push('/users')

const openRestockDialog = (row) => {
  restockForm.medicineId = row.id
  restockForm.medicineName = row.name
  restockForm.suggestQty = Math.max((row.minStock || 20) * 2 - (row.totalStock || 0), 20)
  restockForm.remark = `当前有效库存 ${row.totalStock} ${row.unit}，低于安全线 ${row.minStock}，请及时补货`
  restockDialog.value = true
}

const submitRestock = async () => {
  if (submittingTask.value) return
  submittingTask.value = true
  try {
    await request.post('/tasks/restock', {
      medicineId: restockForm.medicineId,
      suggestQty: restockForm.suggestQty,
      remark: restockForm.remark
    })
    ElMessage.success('补货指令已派发至药师岗位池')
    restockDialog.value = false
    loadData()
  } finally {
    submittingTask.value = false
  }
}

const openRemoveDialog = (row) => {
  removeForm.batchId = row.id
  removeForm.medicineName = row.medicineName
  removeForm.batchNo = row.batchNo
  removeForm.remark = row.remainDays < 0 ? '该批次已过期，请立即下架隔离并报损清零' : '临近效期风险批次，请先下架核查处理'
  removeDialog.value = true
}

const submitRemove = async () => {
  if (submittingTask.value) return
  submittingTask.value = true
  try {
    await request.post('/tasks/remove-batch', {
      batchId: removeForm.batchId,
      remark: removeForm.remark
    })
    ElMessage.success('该批次已禁售锁定，并已通知药师下架清零')
    removeDialog.value = false
    loadData()
  } finally {
    submittingTask.value = false
  }
}

const handleResize = () => {
  chartInstance?.resize()
  computeScrollEffects()
}

const loadData = async () => {
  const res = await request.get('/dashboard/summary')
  summary.value = res.data
  await nextTick()
  if ((res.data.salesTrend || []).length) {
    renderChart(res.data.salesTrend)
  }
  computeScrollEffects()
}

const renderChart = (trend) => {
  if (!trendChartRef.value) return
  if (chartInstance) chartInstance.dispose()
  chartInstance = echarts.init(trendChartRef.value)
  chartInstance.setOption({
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#ffffff',
      borderColor: '#e2e8ee',
      borderWidth: 1,
      textStyle: { color: '#1e293b', fontSize: 13 },
      extraCssText: 'border-radius: 8px; box-shadow: 0 6px 16px rgba(30, 41, 59, 0.08); padding: 8px 12px;'
    },
    grid: { left: 44, right: 20, top: 22, bottom: 26 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.map((t) => t.saleDate),
      axisLine: { lineStyle: { color: '#e5ebf0' } },
      axisTick: { show: false },
      axisLabel: { color: '#7b8a9b', fontSize: 12 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#edf1f5', type: 'dashed' } },
      axisLabel: { color: '#7b8a9b', fontSize: 12 }
    },
    series: [
      {
        name: '销售额(元)',
        type: 'line',
        smooth: 0.35,
        symbol: 'circle',
        symbolSize: 7,
        showSymbol: trend.length <= 2,
        lineStyle: { width: 2, color: '#346b67' },
        itemStyle: { color: '#346b67', borderColor: '#ffffff', borderWidth: 2 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(52, 107, 103, 0.14)' },
            { offset: 1, color: 'rgba(52, 107, 103, 0.01)' }
          ])
        },
        data: trend.map((t) => Number(t.amount))
      }
    ]
  })
}

onMounted(async () => {
  scrollContainer = dashboardRef.value?.closest('.app-main') || null
  if (scrollContainer && !reducedMotion) {
    scrollContainer.addEventListener('scroll', onScroll, { passive: true })
  }
  await loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  scrollContainer?.removeEventListener('scroll', onScroll)
  window.removeEventListener('resize', handleResize)
  if (scrollRaf) cancelAnimationFrame(scrollRaf)
  chartInstance?.dispose()
})
</script>

<style scoped>
.dashboard-editorial {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding-bottom: 12px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-tile {
  background: #ffffff;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: 20px 22px 18px;
  box-shadow: var(--shadow-sm);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  transition: border-color 0.2s ease, box-shadow 0.22s ease, transform 0.22s ease;
}

.stat-tile.is-clickable {
  cursor: pointer;
}

.stat-tile.is-clickable:hover {
  border-color: var(--brand-primary-border);
  box-shadow: 0 6px 18px rgba(30, 41, 59, 0.05);
  transform: translateY(-2px);
}

.stat-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-muted);
  letter-spacing: -0.01em;
}

.stat-value {
  font-size: 31px;
  font-weight: 700;
  letter-spacing: -0.03em;
  color: var(--ink-primary);
  line-height: 1.15;
  margin: 14px 0 16px;
}

.stat-value.primary { color: #346b67; }
.stat-value.warning { color: #b87a28; }
.stat-value.danger { color: #c04848; }

.stat-currency {
  font-size: 20px;
  font-weight: 500;
  margin-right: 3px;
}

.stat-sep {
  opacity: 0.3;
  margin: 0 4px;
  font-weight: 400;
}

.stat-unit {
  font-size: 13px;
  font-weight: 400;
  color: var(--ink-muted);
  margin-left: 4px;
}

.stat-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid var(--border-light);
  font-size: 12px;
  color: var(--ink-muted);
}

.stat-foot strong {
  font-weight: 600;
  color: var(--ink-regular);
}

.stat-link {
  font-weight: 500;
  white-space: nowrap;
  transition: transform 0.18s ease;
}

.stat-tile.is-clickable:hover .stat-link {
  transform: translateX(2px);
}

.stat-link.primary { color: #346b67; }
.stat-link.warn { color: #b87a28; }
.stat-link.danger { color: #c04848; }

.mid-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.42fr) minmax(0, 1fr);
  gap: 16px;
  align-items: stretch;
}

.bottom-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.full-h {
  display: flex;
  flex-direction: column;
}

.full-h :deep(.el-card__body) {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-title {
  font-size: 15.5px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--ink-primary);
}

.card-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--ink-muted);
}

.head-count {
  font-size: 12px;
  font-weight: 500;
  padding: 2px 9px;
  border-radius: 6px;
}

.head-count.warn {
  color: #a66c1f;
  background: #fbf5ea;
}

.head-count.danger {
  color: #b53f3f;
  background: #fbf1f1;
}

.trend-chart-box {
  width: 100%;
  flex: 1;
  min-height: 300px;
}

.chart-empty {
  flex: 1;
  min-height: 280px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.editorial-list {
  display: flex;
  flex-direction: column;
}

.rank-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px 4px;
  border-bottom: 1px solid var(--border-light);
  transition: background-color 0.16s ease, padding-left 0.18s ease;
}

.rank-row:first-child { padding-top: 6px; }
.rank-row:last-child { border-bottom: none; padding-bottom: 4px; }
.rank-row:hover { background: #fafcfc; padding-left: 8px; }

.rank-no {
  width: 24px;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-muted);
  flex-shrink: 0;
}

.rank-no.top { color: var(--brand-primary); }

.rank-main {
  flex: 1;
  min-width: 0;
}

.rank-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rank-qty {
  font-size: 12px;
  color: var(--ink-muted);
  margin-top: 2px;
}

.rank-right {
  width: 100px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}

.rank-amount {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
}

.rank-track {
  width: 76px;
  height: 3px;
  border-radius: 999px;
  background: #edf1f5;
  overflow: hidden;
}

.rank-fill {
  height: 100%;
  border-radius: 999px;
  background: #346b67;
  transition: width 0.45s cubic-bezier(0.22, 1, 0.36, 1);
}

.alert-scroll {
  max-height: 260px;
  overflow-y: auto;
  padding-right: 4px;
}

.alert-row {
  padding: 13px 2px;
  border-bottom: 1px solid var(--border-light);
}

.alert-row:first-child { padding-top: 4px; }
.alert-row:last-child { border-bottom: none; padding-bottom: 4px; }

.alert-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.alert-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.alert-action-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.alert-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.alert-code {
  font-size: 12px;
  color: var(--ink-muted);
  flex-shrink: 0;
}

.stock-bar-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.stock-track {
  flex: 1;
  height: 4px;
  border-radius: 999px;
  background: #f3eae2;
  overflow: hidden;
}

.stock-fill {
  height: 100%;
  border-radius: 999px;
  background: #c88732;
  transform-origin: left center;
  will-change: transform;
}

.stock-ratio {
  font-size: 12.5px;
  color: var(--ink-muted);
  flex-shrink: 0;
}

.stock-ratio strong {
  color: #c04848;
  font-weight: 600;
}

.alert-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--ink-muted);
}

.task-sub-code {
  font-size: 12px;
  color: var(--ink-muted);
}

@media (max-width: 1100px) {
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .mid-grid, .bottom-grid { grid-template-columns: 1fr; }
}
</style>
