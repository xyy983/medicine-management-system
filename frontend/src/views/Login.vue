<template>
  <div class="login-stage" :class="{ 'is-exiting': isExiting }">
    <canvas ref="bgCanvasRef" class="login-canvas" aria-hidden="true"></canvas>

    <div class="login-anchor">
      <div
        ref="loginCardRef"
        class="login-card"
        :class="{ 'is-hovered': cardHovered, 'is-exiting': isExiting }"
        @pointerenter="onCardEnter"
        @pointermove="onCardMove"
        @pointerleave="onCardLeave"
      >
      <div class="login-header">
        <div class="login-logo">
          <el-icon size="24" color="#ffffff"><FirstAidKit /></el-icon>
        </div>
        <h1>医药管理系统</h1>
      </div>

      <el-form :model="form" class="login-form" @keyup.enter="handleLogin">
        <el-form-item>
          <div ref="accountFieldRef" class="account-field">
            <el-input
              v-model="form.username"
              placeholder="请输入账号"
              prefix-icon="User"
              size="large"
              :class="{ 'is-filled-pulse': justFilled }"
              @keydown.esc="showQuickMenu = false"
            >
              <template #suffix>
                <button
                  type="button"
                  class="account-caret-btn"
                  :class="{ open: showQuickMenu }"
                  aria-label="快捷选择账号"
                  @pointerdown.stop.prevent
                  @mousedown.stop.prevent
                  @click.stop.prevent="toggleQuickMenu"
                >
                  <el-icon size="14"><ArrowDown /></el-icon>
                </button>
              </template>
            </el-input>

            <!-- 从右侧小箭头弹性舒展出的在职账号胶囊（动态同步增员/离职，支持超3人滚动） -->
            <div class="quick-drawer" :class="{ 'is-open': showQuickMenu }" :aria-hidden="!showQuickMenu">
              <div class="quick-drawer-inner">
                <div v-if="quickAccounts.length" class="quick-pills" role="listbox">
                  <button
                    v-for="(item, idx) in quickAccounts"
                    :key="item.username"
                    type="button"
                    class="quick-pill"
                    :class="{ active: form.username === item.username }"
                    :style="{ '--open-delay': `${Math.min(idx, 5) * 45}ms` }"
                    :tabindex="showQuickMenu ? 0 : -1"
                    @pointerdown.stop.prevent
                    @click.stop="selectQuickAccount(item)"
                  >
                    <span class="pill-top">
                      <span class="pill-dot"></span>
                      <span class="pill-role">{{ item.realName || roleShortMap[item.role] || item.role }}</span>
                    </span>
                    <span class="pill-id">{{ roleShortMap[item.role] || item.role }} · {{ item.username }}</span>
                  </button>
                </div>
                <div v-else class="quick-empty">暂无在职快捷账号</div>
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item>
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            prefix-icon="Lock"
            size="large"
            show-password
            :class="{ 'is-filled-pulse': justFilled }"
          />
        </el-form-item>

        <el-button
          type="primary"
          size="large"
          :loading="loading"
          class="login-submit"
          :class="{ 'is-success': loginSuccess }"
          @click="handleLogin"
        >
          <span v-if="loginSuccess" class="submit-success-inner">
            <el-icon size="18"><Check /></el-icon>
            <span>已进入</span>
          </span>
          <span v-else>登录</span>
        </el-button>
      </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { getHomePathByRole } from '../router'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const bgCanvasRef = ref(null)
const loginCardRef = ref(null)
const accountFieldRef = ref(null)

const showQuickMenu = ref(false)
const justFilled = ref(false)
const cardHovered = ref(false)
const loginSuccess = ref(false)
const isExiting = ref(false)

const roleShortMap = { ADMIN: '店长', PHARMACIST: '药师', CASHIER: '收银' }
const quickAccounts = ref([
  { realName: '张店长', role: 'ADMIN', username: 'admin' },
  { realName: '李药师', role: 'PHARMACIST', username: 'pharmacist' },
  { realName: '王收银', role: 'CASHIER', username: 'cashier' }
])

const loadActiveAccounts = async () => {
  try {
    const res = await request.get('/auth/active-accounts')
    if (Array.isArray(res.data)) {
      quickAccounts.value = res.data
    }
  } catch {
    // 后端未启动时保留默认回退，不阻断页面渲染
  }
}

let rafId = 0
let pulseTimer = null
let cleanupCanvas = null
let triggerCanvasRipple = null
let cardRect = null

const onCardEnter = () => {
  cardHovered.value = true
  cardRect = loginCardRef.value?.getBoundingClientRect() || null
}

const onCardMove = (e) => {
  const el = loginCardRef.value
  if (!el) return
  if (!cardRect) cardRect = el.getBoundingClientRect()
  const x = e.clientX - cardRect.left
  const y = e.clientY - cardRect.top
  el.style.setProperty('--cx', `${x.toFixed(1)}px`)
  el.style.setProperty('--cy', `${y.toFixed(1)}px`)
}

const onCardLeave = () => {
  cardHovered.value = false
  cardRect = null
}

const toggleQuickMenu = () => {
  showQuickMenu.value = !showQuickMenu.value
}

const selectQuickAccount = (item) => {
  form.username = item.username
  form.password = '123456'
  showQuickMenu.value = false

  // 前景输入框青灰微光脉冲
  justFilled.value = false
  if (pulseTimer) clearTimeout(pulseTimer)
  requestAnimationFrame(() => {
    justFilled.value = true
    pulseTimer = setTimeout(() => {
      justFilled.value = false
    }, 460)
  })

  // 背景粒子场以登录框为中心荡开同心波纹
  if (triggerCanvasRipple) {
    const rect = loginCardRef.value?.getBoundingClientRect()
    const cx = rect ? rect.left + rect.width / 2 : window.innerWidth / 2
    const cy = rect ? rect.top + rect.height / 2 : window.innerHeight / 2
    triggerCanvasRipple(cx, cy)
  }
}

const onDocumentPointerDown = (e) => {
  if (!showQuickMenu.value) return
  if (accountFieldRef.value && !accountFieldRef.value.contains(e.target)) {
    showQuickMenu.value = false
  }
}

const handleLogin = async () => {
  if (loading.value || loginSuccess.value) return
  showQuickMenu.value = false
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  loading.value = true
  try {
    const res = await request.post('/auth/login', form)
    localStorage.setItem('med_token', res.data.token)
    localStorage.setItem('med_user', JSON.stringify(res.data.user))
    loading.value = false
    loginSuccess.value = true

    // 触发一圈舒展的清朗波纹
    if (triggerCanvasRipple) {
      const rect = loginCardRef.value?.getBoundingClientRect()
      const cx = rect ? rect.left + rect.width / 2 : window.innerWidth / 2
      const cy = rect ? rect.top + rect.height / 2 : window.innerHeight / 2
      triggerCanvasRipple(cx, cy, true)
    }

    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const targetPath = getHomePathByRole(res.data.user?.role)
    if (reducedMotion) {
      router.push(targetPath)
      return
    }

    setTimeout(() => {
      isExiting.value = true
      setTimeout(() => {
        router.push(targetPath)
      }, 260)
    }, 130)
  } catch {
    loading.value = false
  }
}

const initMedicalField = () => {
  const canvas = bgCanvasRef.value
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  if (!ctx) return

  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  const palette = ['#4f837f', '#7aa3a0', '#6d8aa3', '#9aa8b6']

  let width = 0
  let height = 0
  let dpr = 1
  let particles = []
  const ripples = []

  const pointer = { x: -9999, y: -9999, tx: -9999, ty: -9999, active: false }

  triggerCanvasRipple = (cx, cy, strong = false) => {
    if (reducedMotion) return
    ripples.push({ x: cx, y: cy, start: performance.now(), strong })
    if (ripples.length > 3) ripples.shift()
  }

  const buildParticles = () => {
    particles = []
    const spacing = 54
    const cols = Math.ceil(width / spacing) + 1
    const rows = Math.ceil(height / spacing) + 1
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const jitterX = (Math.random() - 0.5) * 26
        const jitterY = (Math.random() - 0.5) * 26
        const bx = c * spacing + jitterX
        const by = r * spacing + jitterY
        const kindRoll = Math.random()
        particles.push({
          bx,
          by,
          x: bx,
          y: by,
          vx: 0,
          vy: 0,
          angle: Math.random() * Math.PI * 2,
          phase: Math.random() * Math.PI * 2,
          kind: kindRoll < 0.58 ? 'capsule' : kindRoll < 0.8 ? 'dot' : 'cross',
          size: 4.2 + Math.random() * 2.8,
          color: palette[Math.floor(Math.random() * palette.length)]
        })
      }
    }
  }

  const resize = () => {
    dpr = Math.min(window.devicePixelRatio || 1, 2)
    width = window.innerWidth
    height = window.innerHeight
    canvas.width = Math.floor(width * dpr)
    canvas.height = Math.floor(height * dpr)
    canvas.style.width = `${width}px`
    canvas.style.height = `${height}px`
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    buildParticles()
    if (reducedMotion) draw(0)
  }

  const onPointerMove = (e) => {
    pointer.tx = e.clientX
    pointer.ty = e.clientY
    pointer.active = true
  }

  const onPointerLeave = () => {
    pointer.active = false
  }

  const draw = (time) => {
    ctx.clearRect(0, 0, width, height)

    const now = performance.now()
    const rippleDuration = 950
    const maxRippleR = Math.max(width, height) * 0.62
    for (let k = ripples.length - 1; k >= 0; k--) {
      if (now - ripples[k].start > rippleDuration) {
        ripples.splice(k, 1)
      }
    }

    const targetX = pointer.active ? pointer.tx : width * 0.5 + Math.cos(time * 0.00045) * 140
    const targetY = pointer.active ? pointer.ty : height * 0.5 + Math.sin(time * 0.00038) * 90
    if (pointer.x < -1000) {
      pointer.x = targetX
      pointer.y = targetY
    } else {
      pointer.x += (targetX - pointer.x) * 0.1
      pointer.y += (targetY - pointer.y) * 0.1
    }

    const influenceRadius = 260
    const ringRadius = 150

    for (let i = 0; i < particles.length; i++) {
      const p = particles[i]
      const dx = p.x - pointer.x
      const dy = p.y - pointer.y
      const dist = Math.hypot(dx, dy) || 1

      let targetOffsetX = Math.cos(time * 0.0007 + p.phase) * 3.5
      let targetOffsetY = Math.sin(time * 0.0006 + p.phase) * 3.5

      let alpha = 0.32
      let scale = 1
      let drawAngle = p.angle + Math.sin(time * 0.0006 + p.phase) * 0.25

      if (dist < influenceRadius) {
        const ratio = 1 - dist / influenceRadius
        const ringBand = Math.exp(-Math.pow((dist - ringRadius) / 85, 2))
        const push = ratio * 30
        targetOffsetX += (dx / dist) * push
        targetOffsetY += (dy / dist) * push
        drawAngle = Math.atan2(dy, dx) + Math.PI / 2
        alpha = Math.min(0.92, 0.32 + ringBand * 0.55 + ratio * 0.22)
        scale = 1 + ringBand * 0.45
      }

      for (let k = 0; k < ripples.length; k++) {
        const rp = ripples[k]
        const progress = (now - rp.start) / rippleDuration
        const eased = 1 - Math.pow(1 - progress, 3)
        const currentR = 50 + eased * maxRippleR * (rp.strong ? 1.25 : 1)
        const rdx = p.bx - rp.x
        const rdy = p.by - rp.y
        const rDist = Math.hypot(rdx, rdy) || 1
        const bandWidth = rp.strong ? 96 : 72
        const band = Math.exp(-Math.pow((rDist - currentR) / bandWidth, 2))
        const fade = 1 - progress
        if (band > 0.02) {
          const wavePush = band * fade * (rp.strong ? 42 : 26)
          targetOffsetX += (rdx / rDist) * wavePush
          targetOffsetY += (rdy / rDist) * wavePush
          alpha = Math.min(0.96, alpha + band * fade * (rp.strong ? 0.62 : 0.52))
          scale += band * fade * (rp.strong ? 0.55 : 0.42)
          drawAngle = Math.atan2(rdy, rdx) + Math.PI / 2
        }
      }

      p.vx = (p.vx + (p.bx + targetOffsetX - p.x) * 0.09) * 0.78
      p.vy = (p.vy + (p.by + targetOffsetY - p.y) * 0.09) * 0.78
      p.x += p.vx
      p.y += p.vy

      ctx.save()
      ctx.translate(p.x, p.y)
      ctx.rotate(drawAngle)
      ctx.globalAlpha = alpha
      ctx.fillStyle = p.color
      ctx.strokeStyle = p.color

      const s = p.size * scale
      if (p.kind === 'capsule') {
        ctx.lineWidth = 2.6
        ctx.lineCap = 'round'
        ctx.beginPath()
        ctx.moveTo(-s, 0)
        ctx.lineTo(s, 0)
        ctx.stroke()
      } else if (p.kind === 'cross') {
        const arm = s * 0.76
        ctx.lineWidth = 2
        ctx.lineCap = 'round'
        ctx.beginPath()
        ctx.moveTo(-arm, 0)
        ctx.lineTo(arm, 0)
        ctx.moveTo(0, -arm)
        ctx.lineTo(0, arm)
        ctx.stroke()
      } else {
        ctx.beginPath()
        ctx.arc(0, 0, s * 0.46, 0, Math.PI * 2)
        ctx.fill()
      }
      ctx.restore()
    }
  }

  const loop = (t) => {
    draw(t)
    rafId = window.requestAnimationFrame(loop)
  }

  resize()
  window.addEventListener('resize', resize)
  window.addEventListener('pointermove', onPointerMove, { passive: true })
  window.addEventListener('pointerleave', onPointerLeave)

  if (!reducedMotion) {
    rafId = window.requestAnimationFrame(loop)
  }

  cleanupCanvas = () => {
    window.cancelAnimationFrame(rafId)
    window.removeEventListener('resize', resize)
    window.removeEventListener('pointermove', onPointerMove)
    window.removeEventListener('pointerleave', onPointerLeave)
  }
}

onMounted(() => {
  initMedicalField()
  loadActiveAccounts()
  document.addEventListener('pointerdown', onDocumentPointerDown)
})

onBeforeUnmount(() => {
  cleanupCanvas?.()
  document.removeEventListener('pointerdown', onDocumentPointerDown)
  if (pulseTimer) clearTimeout(pulseTimer)
})
</script>

<style scoped>
.login-stage {
  position: relative;
  min-height: 100vh;
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 24px;
  background: #f5f7f8;
  overflow: hidden;
}

.login-canvas {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  transition: opacity 0.28s ease;
}

.login-stage.is-exiting .login-canvas {
  opacity: 0;
}

.login-anchor {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 580px;
  min-height: 394px;
  height: 394px;
}

.login-card {
  position: relative;
  width: 100%;
  padding: 58px 72px;
  border-radius: 26px;
  background: rgba(255, 255, 255, 0.28);
  backdrop-filter: blur(2.5px) saturate(120%);
  -webkit-backdrop-filter: blur(2.5px) saturate(120%);
  border: 1px solid rgba(148, 163, 184, 0.32);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.85),
    0 18px 42px rgba(30, 41, 59, 0.06);
  transition:
    transform 0.26s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.24s ease,
    box-shadow 0.4s cubic-bezier(0.22, 1, 0.36, 1),
    border-color 0.35s ease;
}

.login-card.is-exiting {
  opacity: 0;
  transform: translateY(-14px) scale(0.965);
  pointer-events: none;
}

/* 仅照亮 1.5px 卡片边框的随动玉石微光，不糊化内部内容 */
.login-card::before {
  content: '';
  position: absolute;
  inset: -1px;
  border-radius: inherit;
  padding: 1.5px;
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.35s ease;
  background: radial-gradient(
    260px circle at var(--cx, 50%) var(--cy, 50%),
    rgba(52, 107, 103, 0.65),
    rgba(122, 163, 160, 0.28) 45%,
    transparent 75%
  );
  -webkit-mask:
    linear-gradient(#fff 0 0) content-box,
    linear-gradient(#fff 0 0);
  -webkit-mask-composite: xor;
  mask-composite: exclude;
}

.login-card.is-hovered {
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.92),
    0 22px 48px rgba(52, 107, 103, 0.09);
}

.login-card.is-hovered::before {
  opacity: 1;
}

.login-header {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-bottom: 38px;
}

.login-logo {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--brand-primary);
  flex-shrink: 0;
}

.login-header h1 {
  margin: 0;
  font-size: 27px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--ink-primary);
  line-height: 1.2;
}

.login-card :deep(.el-form-item) {
  margin-bottom: 22px;
}

.account-field {
  width: 100%;
}

.login-card :deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.65);
  border-radius: 12px !important;
  padding: 4px 16px;
  height: 48px;
  transition: background-color 0.2s ease, box-shadow 0.28s ease;
}

.login-card :deep(.el-input__wrapper.is-focus) {
  background: rgba(255, 255, 255, 0.9);
}

.login-card :deep(.is-filled-pulse .el-input__wrapper) {
  background: rgba(255, 255, 255, 0.92);
  box-shadow:
    0 0 0 1.5px var(--brand-primary),
    0 0 0 5px rgba(52, 107, 103, 0.14) !important;
}

.account-caret-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--ink-muted);
  cursor: pointer;
  transition:
    transform 0.38s cubic-bezier(0.34, 1.56, 0.64, 1),
    color 0.18s ease,
    background-color 0.18s ease;
}

.account-caret-btn:hover {
  color: var(--brand-primary);
  background: rgba(52, 107, 103, 0.1);
}

.account-caret-btn:active {
  transform: scale(0.88);
}

.account-caret-btn.open {
  transform: rotate(180deg);
  color: var(--brand-primary);
  background: rgba(52, 107, 103, 0.1);
}

/* 灵动原位呼吸抽屉：平滑推开密码框，不遮挡表单 */
.quick-drawer {
  display: grid;
  grid-template-rows: 0fr;
  opacity: 0;
  margin-top: 0;
  pointer-events: none;
  transition:
    grid-template-rows 0.4s cubic-bezier(0.22, 1, 0.36, 1),
    opacity 0.22s ease,
    margin-top 0.4s cubic-bezier(0.22, 1, 0.36, 1);
}

.quick-drawer.is-open {
  grid-template-rows: 1fr;
  opacity: 1;
  margin-top: 12px;
  pointer-events: auto;
}

.quick-drawer-inner {
  overflow: hidden;
  padding: 4px 2px;
}

.quick-pills {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  max-height: 148px;
  overflow-y: auto;
  padding: 2px;
}

.quick-empty {
  text-align: center;
  padding: 12px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

/* 三枚胶囊从右侧箭头方向按序弹射展开 */
.quick-pill {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 10px 8px;
  border-radius: 12px;
  border: 1px solid rgba(132, 162, 159, 0.45);
  background: rgba(233, 241, 240, 0.88);
  box-shadow: 0 2px 6px rgba(30, 41, 59, 0.045);
  cursor: pointer;
  opacity: 0;
  transform: translate3d(26px, -10px, 0) scale(0.76) rotate(3deg);
  transition:
    transform 0.18s cubic-bezier(0.4, 0, 1, 1),
    opacity 0.14s ease,
    border-color 0.2s ease,
    background-color 0.2s ease,
    box-shadow 0.24s ease;
  transition-delay: 0ms;
}

/* 悬停轻扫光泽 */
.quick-pill::after {
  content: '';
  position: absolute;
  top: 0;
  left: -120%;
  width: 75%;
  height: 100%;
  pointer-events: none;
  background: linear-gradient(
    110deg,
    transparent 0%,
    rgba(255, 255, 255, 0.72) 50%,
    transparent 100%
  );
  transition: left 0.55s cubic-bezier(0.22, 1, 0.36, 1);
}

.quick-drawer.is-open .quick-pill {
  opacity: 1;
  transform: translate3d(0, 0, 0) scale(1) rotate(0deg);
  transition:
    transform 0.46s cubic-bezier(0.34, 1.48, 0.64, 1),
    opacity 0.24s ease,
    border-color 0.2s ease,
    background-color 0.2s ease,
    box-shadow 0.24s ease;
  transition-delay: var(--open-delay, 0ms), var(--open-delay, 0ms), 0ms, 0ms, 0ms;
}

.quick-drawer.is-open .quick-pill:hover {
  transform: translate3d(0, -3px, 0) scale(1.025);
  border-color: var(--brand-primary);
  background: rgba(218, 232, 230, 0.96);
  box-shadow: 0 10px 22px -6px rgba(52, 107, 103, 0.22);
  transition-delay: 0ms;
}

.quick-drawer.is-open .quick-pill:hover::after {
  left: 145%;
}

.quick-drawer.is-open .quick-pill:active {
  transform: translate3d(0, 0, 0) scale(0.96);
  transition-delay: 0ms;
}

.quick-pill.active {
  border-color: var(--brand-primary);
  background: rgba(218, 232, 230, 0.96);
}

.pill-top {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.pill-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #8fa6a4;
  transition:
    background-color 0.2s ease,
    transform 0.28s cubic-bezier(0.34, 1.56, 0.64, 1),
    box-shadow 0.28s ease;
}

.quick-pill:hover .pill-dot,
.quick-pill.active .pill-dot {
  background: var(--brand-primary);
  transform: scale(1.25);
  box-shadow: 0 0 0 4px rgba(52, 107, 103, 0.16);
}

.pill-role {
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0;
  color: var(--ink-primary);
  transition: color 0.18s ease, letter-spacing 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.quick-pill:hover .pill-role,
.quick-pill.active .pill-role {
  color: var(--brand-primary);
  letter-spacing: 0.03em;
}

.pill-id {
  font-size: 11px;
  color: #5b6d7c;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.login-submit {
  position: relative;
  overflow: hidden;
  width: 100%;
  height: 48px;
  margin-top: 8px;
  border-radius: 12px !important;
  font-size: 16px !important;
  font-weight: 600 !important;
  letter-spacing: 0.06em;
  transition:
    transform 0.24s cubic-bezier(0.22, 1, 0.36, 1),
    box-shadow 0.28s ease,
    background-color 0.2s ease !important;
}

.login-submit::after {
  content: '';
  position: absolute;
  top: 0;
  left: -110%;
  width: 65%;
  height: 100%;
  pointer-events: none;
  background: linear-gradient(
    110deg,
    transparent 0%,
    rgba(255, 255, 255, 0.22) 50%,
    transparent 100%
  );
  transition: left 0.6s cubic-bezier(0.22, 1, 0.36, 1);
}

.login-submit:hover {
  transform: translateY(-1.5px);
  box-shadow: 0 10px 24px -8px rgba(52, 107, 103, 0.45);
}

.login-submit:hover::after {
  left: 145%;
}

.login-submit:active {
  transform: translateY(0) scale(0.985);
}

.login-submit.is-success {
  background-color: #2b5d59 !important;
  border-color: #2b5d59 !important;
  transform: none;
}

.submit-success-inner {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  letter-spacing: 0.1em;
  animation: checkPop 0.26s cubic-bezier(0.34, 1.56, 0.64, 1) both;
}

@keyframes checkPop {
  from {
    opacity: 0;
    transform: scale(0.8);
  }
  to {
    opacity: 1;
    transform: scale(1);
  }
}

@media (max-width: 640px) {
  .login-anchor {
    height: 366px;
  }
  .login-card {
    padding: 44px 28px;
  }
}
</style>
