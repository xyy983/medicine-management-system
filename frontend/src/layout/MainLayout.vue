<template>
  <div class="app-shell">
    <!-- 顶部一体式水平导航栏 -->
    <header class="app-topbar" :class="{ 'is-scrolled': isScrolled }">
      <div class="topbar-inner">
        <!-- 左侧品牌 -->
        <div class="brand-wrap" @click="goHome">
          <div class="brand-logo">
            <el-icon size="18" color="#ffffff"><FirstAidKit /></el-icon>
          </div>
          <span class="brand-title">医药管理系统</span>
        </div>

        <!-- 中部水平导航（1项以上显示滑动切换栏，单页角色显示简洁模块名） -->
        <nav v-if="menus.length > 1" ref="navRef" class="top-nav" aria-label="主导航">
          <span
            class="nav-slider"
            :class="{ ready: slider.ready }"
            :style="{
              width: `${slider.width}px`,
              transform: `translateX(${slider.left}px)`
            }"
            aria-hidden="true"
          ></span>
          <router-link
            v-for="item in menus"
            :key="item.path"
            :ref="(el) => setNavItemRef(item.path, el)"
            :to="item.path"
            class="top-nav-item"
            :class="{ 'is-active': route.path === item.path }"
          >
            <el-icon size="15" class="nav-icon"><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </router-link>
        </nav>

        <div v-else class="single-mode-title">
          <el-icon size="15" class="single-mode-icon"><ShoppingCart /></el-icon>
          <span>{{ route.meta.title || '销售出库收银' }}</span>
        </div>

        <!-- 右侧用户信息与快捷操作 -->
        <div class="topbar-right">
          <button
            v-if="user.role === 'PHARMACIST'"
            type="button"
            class="task-trigger-btn"
            :class="{ 'has-pending': pendingTaskCount > 0 }"
            @click="openTaskDrawer"
          >
            <el-icon size="15"><Bell /></el-icon>
            <span>待办任务</span>
            <span v-if="pendingTaskCount > 0" class="task-badge tabular-nums">{{ pendingTaskCount }}</span>
          </button>

          <span class="date-label tabular-nums">{{ todayText }}</span>
          <span class="topbar-divider"></span>

          <div class="user-chip">
            <span class="user-avatar">{{ avatarLetter }}</span>
            <span class="user-name">{{ user.realName || user.username || '当前用户' }}</span>
            <span class="user-role-tag">{{ shortRoleLabel(user.role) }}</span>
          </div>

          <el-button size="small" text class="icon-action-btn" @click="pwdDialog = true">
            <el-icon style="margin-right: 3px"><Lock /></el-icon>
            改密
          </el-button>
          <el-button size="small" text class="icon-action-btn logout-btn" @click="logout">
            <el-icon style="margin-right: 3px"><SwitchButton /></el-icon>
            退出
          </el-button>
        </div>
      </div>
      <!-- 1:1 滚动绑定阅读进度细线 -->
      <div class="scroll-progress-track" aria-hidden="true">
        <div class="scroll-progress-bar" :style="{ transform: `scaleX(${scrollProgress})` }"></div>
      </div>
    </header>

    <!-- 主内容区 -->
    <main ref="mainScrollRef" class="app-main" @scroll.passive="onMainScroll">
      <div class="main-container">
        <router-view v-slot="{ Component }">
          <Transition name="page-fade" mode="out-in">
            <div :key="route.path" class="page-view-wrap">
              <component :is="Component" />
            </div>
          </Transition>
        </router-view>
      </div>
    </main>

    <!-- 药师岗位待办任务抽屉（按岗位池继承，换人无缝承接） -->
    <el-drawer
      v-model="taskDrawerVisible"
      title="药师岗位待办任务"
      size="460px"
      direction="rtl"
    >
      <div class="task-drawer-head">
        <el-radio-group v-model="taskFilter" size="small" @change="loadTasks">
          <el-radio-button value="PENDING">待处理 ({{ pendingTaskCount }})</el-radio-button>
          <el-radio-button value="DONE">已完成</el-radio-button>
          <el-radio-button value="">全部</el-radio-button>
        </el-radio-group>
        <el-button size="small" text @click="loadTasks">刷新</el-button>
      </div>

      <div v-if="taskList.length" class="task-list">
        <div v-for="t in taskList" :key="t.id" class="task-item" :class="{ done: t.status === 'DONE' }">
          <div class="task-item-top">
            <el-tag
              :type="t.taskType === 'REMOVE_BATCH' ? 'danger' : t.taskType === 'SHORTAGE_REPORT' ? 'warning' : 'primary'"
              size="small"
            >
              {{ taskTypeLabel(t.taskType) }}
            </el-tag>
            <span class="task-time tabular-nums">{{ String(t.createTime || '').replace('T', ' ').slice(0, 16) }}</span>
          </div>

          <div class="task-med-name">{{ t.medicineName }} <span class="task-spec">{{ t.spec }}</span></div>

          <div class="task-detail-lines">
            <div v-if="t.taskType === 'REMOVE_BATCH'" class="tabular-nums">
              批号：<strong>{{ t.batchNo }}</strong> · 有效期：{{ t.expireDate }} · 当前库存：{{ t.batchQuantity ?? 0 }} {{ t.unit }}
            </div>
            <div v-else class="tabular-nums">
              建议补货：<strong>{{ t.suggestQty || 20 }}</strong> {{ t.unit }}
            </div>
            <div v-if="t.remark" class="task-remark">说明：{{ t.remark }}</div>
            <div class="task-people">
              发起人：{{ t.creatorName }}
              <el-tag v-if="t.creatorStatus === 0" type="info" size="small" style="margin-left: 4px">已离职</el-tag>
              <template v-if="t.status === 'DONE'">
                · 处理人：{{ t.handlerName }}
                <el-tag v-if="t.handlerStatus === 0" type="info" size="small" style="margin-left: 4px">已离职</el-tag>
              </template>
            </div>
            <div v-if="t.status === 'DONE' && t.handleNote" class="task-done-note">
              结果：{{ t.handleNote }}
            </div>
          </div>

          <div v-if="t.status === 'PENDING'" class="task-actions">
            <el-button
              v-if="t.taskType === 'REMOVE_BATCH'"
              type="danger"
              size="small"
              @click="handleCompleteRemove(t)"
            >
              一键下架清零
            </el-button>
            <el-button
              v-else
              type="primary"
              size="small"
              @click="goInboundForTask(t)"
            >
              去采购入库
            </el-button>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无任务记录" :image-size="60" />
    </el-drawer>

    <!-- 修改密码弹窗 -->
    <el-dialog v-model="pwdDialog" title="修改个人密码" width="400px">
      <el-form :model="pwdForm" label-width="80px">
        <el-form-item label="原密码">
          <el-input v-model="pwdForm.oldPassword" type="password" placeholder="请输入原密码" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" placeholder="请输入新密码" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialog = false">取消</el-button>
        <el-button type="primary" @click="submitPwd">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, nextTick, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'
import { getCurrentUser, getHomePathByRole } from '../router'

const route = useRoute()
const router = useRouter()
const user = ref(getCurrentUser())

const pwdDialog = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '' })

const taskDrawerVisible = ref(false)
const taskFilter = ref('PENDING')
const taskList = ref([])
const pendingTaskCount = ref(0)
let taskPollTimer = null

const taskTypeLabel = (type) => {
  const map = {
    RESTOCK: '店长补货指令',
    REMOVE_BATCH: '店长下架禁售',
    SHORTAGE_REPORT: '收银员报缺'
  }
  return map[type] || type
}

const loadPendingCount = async () => {
  if (user.value.role !== 'PHARMACIST') return
  try {
    const res = await request.get('/tasks/pending-count')
    pendingTaskCount.value = Number(res.data || 0)
  } catch {
    // 静默忽略轮询异常
  }
}

const loadTasks = async () => {
  if (user.value.role !== 'PHARMACIST') return
  const res = await request.get('/tasks', { params: { status: taskFilter.value || undefined } })
  taskList.value = res.data || []
  await loadPendingCount()
}

const openTaskDrawer = async () => {
  taskDrawerVisible.value = true
  await loadTasks()
}

const goInboundForTask = (task) => {
  taskDrawerVisible.value = false
  router.push({
    path: '/inbound',
    query: {
      medicineId: String(task.medicineId),
      suggestQty: String(task.suggestQty || 20),
      t: String(Date.now())
    }
  })
}

const handleCompleteRemove = async (task) => {
  await ElMessageBox.confirm(
    `确认将【${task.medicineName}（批号 ${task.batchNo}）】库存报损清零并完成该下架任务吗？`,
    '下架清零确认',
    { type: 'warning' }
  )
  await request.post(`/tasks/${task.id}/complete-remove`, { handleNote: '已核对下架并报损清零' })
  ElMessage.success('批次库存已清零，下架任务已完成')
  await loadTasks()
  window.dispatchEvent(new Event('med-tasks-updated'))
}

const onTasksUpdated = () => {
  loadPendingCount()
  if (taskDrawerVisible.value) {
    loadTasks()
  }
}

const navRef = ref(null)
const mainScrollRef = ref(null)
const navItemRefs = new Map()
const slider = reactive({ left: 0, width: 0, ready: false })
const scrollProgress = ref(0)
const isScrolled = ref(false)
let scrollRaf = 0

const updateScrollState = () => {
  scrollRaf = 0
  const el = mainScrollRef.value
  if (!el) return
  const maxScroll = el.scrollHeight - el.clientHeight
  isScrolled.value = el.scrollTop > 8
  scrollProgress.value = maxScroll > 4 ? Math.min(1, Math.max(0, el.scrollTop / maxScroll)) : 0
}

const onMainScroll = () => {
  if (!scrollRaf) {
    scrollRaf = requestAnimationFrame(updateScrollState)
  }
}

const setNavItemRef = (path, el) => {
  const dom = el?.$el || el
  if (dom) {
    navItemRefs.set(path, dom)
  } else {
    navItemRefs.delete(path)
  }
}

const updateSlider = () => {
  const activeEl = navItemRefs.get(route.path)
  if (!activeEl) {
    slider.ready = false
    return
  }
  slider.left = activeEl.offsetLeft
  slider.width = activeEl.offsetWidth
  if (!slider.ready) {
    requestAnimationFrame(() => {
      slider.ready = true
    })
  }
}

const todayText = computed(() => {
  const now = new Date()
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][now.getDay()]
  return `${now.getMonth() + 1}月${now.getDate()}日 ${week}`
})

const allMenus = [
  { path: '/dashboard', label: '工作台概览', icon: 'DataAnalysis', roles: ['ADMIN'] },
  { path: '/outbound', label: '销售出库收银', icon: 'ShoppingCart', roles: ['CASHIER'] },
  { path: '/stock', label: '库存批次与预警', icon: 'Warning', roles: ['ADMIN', 'PHARMACIST'] },
  { path: '/inbound', label: '采购入库管理', icon: 'Box', roles: ['PHARMACIST'] },
  { path: '/medicines', label: '药品档案管理', icon: 'Memo', roles: ['PHARMACIST'] },
  { path: '/suppliers', label: '供应商管理', icon: 'OfficeBuilding', roles: ['PHARMACIST'] },
  { path: '/users', label: '员工账号管理', icon: 'User', roles: ['ADMIN'] }
]

const menus = computed(() =>
  allMenus.filter((item) => item.roles.includes(user.value.role))
)

const avatarLetter = computed(() => {
  const name = user.value.realName || user.value.username || 'M'
  return name.slice(0, 1).toUpperCase()
})

const shortRoleLabel = (role) => {
  const map = { ADMIN: '店长', PHARMACIST: '药师', CASHIER: '收银' }
  return map[role] || role
}

const goHome = () => {
  const target = getHomePathByRole(user.value.role)
  if (route.path !== target) {
    router.push(target)
  }
}

const submitPwd = async () => {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写完整密码信息')
    return
  }
  if (pwdForm.newPassword.length < 6) {
    ElMessage.warning('新密码长度不能少于 6 位')
    return
  }
  if (pwdForm.oldPassword === pwdForm.newPassword) {
    ElMessage.warning('新密码不能与原密码相同')
    return
  }
  await request.post('/auth/password', pwdForm)
  ElMessage.success('密码修改成功，请重新登录')
  pwdDialog.value = false
  logout()
}

const logout = () => {
  localStorage.removeItem('med_token')
  localStorage.removeItem('med_user')
  router.push('/login')
}

watch(
  () => route.path,
  async () => {
    await nextTick()
    updateSlider()
    loadPendingCount()
    if (mainScrollRef.value) {
      mainScrollRef.value.scrollTop = 0
    }
    scrollProgress.value = 0
    isScrolled.value = false
  }
)

onMounted(async () => {
  await nextTick()
  updateSlider()
  updateScrollState()
  loadPendingCount()
  window.addEventListener('resize', updateSlider)
  window.addEventListener('resize', updateScrollState)
  window.addEventListener('med-tasks-updated', onTasksUpdated)
  if (user.value.role === 'PHARMACIST') {
    taskPollTimer = setInterval(loadPendingCount, 20000)
  }
  if (document.fonts?.ready) {
    document.fonts.ready.then(() => updateSlider())
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', updateSlider)
  window.removeEventListener('resize', updateScrollState)
  window.removeEventListener('med-tasks-updated', onTasksUpdated)
  if (taskPollTimer) clearInterval(taskPollTimer)
  if (scrollRaf) cancelAnimationFrame(scrollRaf)
})
</script>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: var(--surface-canvas);
  overflow: hidden;
}

.app-topbar {
  position: relative;
  z-index: 10;
  height: 62px;
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.96);
  border-bottom: 1px solid var(--border-color);
  box-shadow: 0 1px 3px rgba(30, 41, 59, 0.03);
  transition: box-shadow 0.28s ease, background-color 0.28s ease;
  animation: topbarSlideIn 0.32s cubic-bezier(0.22, 1, 0.36, 1) backwards;
}

.app-topbar.is-scrolled {
  background: rgba(255, 255, 255, 0.99);
  box-shadow: 0 6px 20px rgba(30, 41, 59, 0.06);
}

.scroll-progress-track {
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  pointer-events: none;
  overflow: hidden;
}

.scroll-progress-bar {
  width: 100%;
  height: 100%;
  background: linear-gradient(90deg, #5a8c88 0%, #346b67 100%);
  transform-origin: left center;
  will-change: transform;
}

.topbar-inner {
  height: 100%;
  max-width: 1480px;
  margin: 0 auto;
  padding: 0 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.brand-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  flex-shrink: 0;
}

.brand-logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--brand-primary);
  flex-shrink: 0;
}

.brand-title {
  font-size: 16.5px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
  white-space: nowrap;
}

/* 顶部居中水平导航 + 滑动胶囊指示器 */
.top-nav {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border-radius: 12px;
  background: var(--surface-subtle);
  border: 1px solid var(--border-light);
}

.nav-slider {
  position: absolute;
  top: 4px;
  left: 0;
  height: calc(100% - 8px);
  border-radius: 9px;
  background: #ffffff;
  border: 1px solid var(--brand-primary-border);
  box-shadow: 0 2px 6px rgba(52, 107, 103, 0.08);
  opacity: 0;
  pointer-events: none;
}

.nav-slider.ready {
  opacity: 1;
  transition:
    transform 0.32s cubic-bezier(0.22, 1, 0.36, 1),
    width 0.32s cubic-bezier(0.22, 1, 0.36, 1),
    opacity 0.2s ease;
}

.top-nav-item {
  position: relative;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 15px;
  border-radius: 9px;
  text-decoration: none;
  outline: none;
  color: var(--ink-regular);
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: -0.01em;
  white-space: nowrap;
  transition: color 0.18s ease;
}

.top-nav-item:focus {
  outline: none;
}

.top-nav-item:focus-visible {
  box-shadow: 0 0 0 2px rgba(52, 107, 103, 0.28);
}

.top-nav-item:hover {
  color: var(--ink-primary);
}

.top-nav-item.is-active {
  color: var(--brand-primary);
  font-weight: 600;
}

.nav-icon {
  color: inherit;
  opacity: 0.85;
}

.single-mode-title {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 16px;
  border-radius: 10px;
  background: var(--brand-primary-soft);
  border: 1px solid var(--brand-primary-border);
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--brand-primary);
}

.single-mode-icon {
  color: var(--brand-primary);
}

/* 右侧信息与按钮 */
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.date-label {
  font-size: 12.5px;
  color: var(--ink-muted);
  white-space: nowrap;
}

.topbar-divider {
  width: 1px;
  height: 14px;
  background: var(--border-color);
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 10px 4px 5px;
  border-radius: 999px;
  background: var(--surface-subtle);
  border: 1px solid var(--border-light);
}

.user-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11.5px;
  font-weight: 600;
  color: #ffffff;
  background: var(--brand-primary);
  flex-shrink: 0;
}

.user-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-primary);
  white-space: nowrap;
}

.user-role-tag {
  font-size: 11px;
  color: var(--brand-primary);
  background: var(--brand-primary-soft);
  padding: 1px 6px;
  border-radius: 6px;
}

.icon-action-btn {
  padding: 5px 8px !important;
  color: var(--ink-regular) !important;
}

.icon-action-btn:hover {
  color: var(--brand-primary) !important;
  background: var(--brand-primary-soft) !important;
}

.logout-btn:hover {
  color: #c04848 !important;
  background: #fbf1f1 !important;
}

.task-trigger-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--border-color);
  background: var(--surface-subtle);
  color: var(--ink-regular);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease, color 0.18s ease;
}

.task-trigger-btn:hover {
  border-color: var(--brand-primary);
  color: var(--brand-primary);
  background: var(--brand-primary-soft);
}

.task-trigger-btn.has-pending {
  border-color: rgba(192, 72, 72, 0.35);
  background: #fbf3f3;
  color: #a83c3c;
}

.task-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #c04848;
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.task-drawer-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-item {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--border-color);
  background: #ffffff;
}

.task-item.done {
  background: var(--surface-subtle);
  opacity: 0.82;
}

.task-item-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}

.task-time {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.task-med-name {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink-primary);
  margin-bottom: 6px;
}

.task-spec {
  font-size: 12px;
  font-weight: 400;
  color: var(--ink-muted);
  margin-left: 4px;
}

.task-detail-lines {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12.5px;
  color: var(--ink-regular);
}

.task-remark {
  color: var(--ink-primary);
}

.task-people {
  font-size: 12px;
  color: var(--ink-muted);
}

.task-done-note {
  font-size: 12px;
  color: var(--brand-primary);
}

.task-actions {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--border-light);
  display: flex;
  justify-content: flex-end;
}

/* 主工作区 */
.app-main {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 20px 24px 28px;
  animation: mainRiseIn 0.36s cubic-bezier(0.22, 1, 0.36, 1) 0.06s backwards;
}

.main-container {
  max-width: 1432px;
  margin: 0 auto;
  width: 100%;
}

.page-view-wrap {
  min-height: 100%;
}

.page-fade-enter-active {
  transition: opacity 0.2s ease, transform 0.22s cubic-bezier(0.22, 1, 0.36, 1);
}

.page-fade-leave-active {
  transition: opacity 0.14s ease, transform 0.14s ease;
}

.page-fade-enter-from {
  opacity: 0;
  transform: translateY(6px);
}

.page-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@keyframes topbarSlideIn {
  from {
    opacity: 0;
    transform: translateY(-10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes mainRiseIn {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 1080px) {
  .date-label,
  .topbar-divider {
    display: none;
  }
  .topbar-inner {
    padding: 0 16px;
  }
  .top-nav-item {
    padding: 6px 11px;
    font-size: 13px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .app-topbar,
  .app-main {
    animation: none;
  }
  .nav-slider.ready,
  .page-fade-enter-active,
  .page-fade-leave-active {
    transition: none;
  }
}
</style>
