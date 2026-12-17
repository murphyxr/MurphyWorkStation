/**
 * useStarfield —— 宇宙星场（FR-BGD-002/003/004/005）
 * 参数取自 MWS-SPEC-001 附录 B.4 / B.5，视觉与 `_deploy/design/login.html` 一致。
 * 增强：resize 防抖 200ms（NFR-PERF-004）、DPR ≤ 2（NFR-PERF-002）、页面隐藏暂停
 * rAF、reduced-motion 只画一帧静态星点、卸载清理监听。canvas 无法引用 CSS 变量，
 * 色值集中在 STAR_PALETTE / SHOOT_* 常量。
 */
import { onBeforeUnmount, onMounted } from 'vue'

/** 附录 B.4 星点参数 */
const STAR_AREA = 6200
const STAR_MAX = 480
const BAND_RATIO = 0.58
const BAND_CENTER = 0.46
const BAND_SLOPE = 0.34
const BAND_SIGMA = 0.075
const FLARE_RATIO = 0.022
const TWINKLE = [0.65, 0.35]
/** 附录 B.5 流星参数 */
const SHOOT_PROBABILITY = 0.009
const SHOOT_MAX = 3
const SHOOT_LIFE_MIN = 70
const SHOOT_TRAIL_SCALE = 9
const SHOOT_HEAD_RADIUS = 9
/** FR-BGD-004 光标交互 */
const POINTER_LIGHT_RADIUS = 161
const POINTER_LIGHT_BOOST = 0.5
const POINTER_RADIUS_SQ = POINTER_LIGHT_RADIUS * POINTER_LIGHT_RADIUS
const PARALLAX_X = 26
const PARALLAX_Y = 18
/** NFR-PERF-002 / NFR-PERF-004 */
const DPR_CAP = 2
const RESIZE_DEBOUNCE = 200
const FRAME_STEP = 0.016
/** 色温分布：白 72% / #bad4ff 21% / #ffe8d6 7% */
const STAR_PALETTE = [{ max: 0.72, rgb: '255,255,255' }, { max: 0.93, rgb: '186,212,255' },
  { max: 1, rgb: '255,232,214' }]
const FLARE_RGB = '220,240,255'
const FLARE_EDGE_RGB = '190,225,255'
const SHOOT_HEAD_RGB = '200,235,255'
const SHOOT_TAIL_RGB = '140,200,255'
const OFFSCREEN = -9999
function pickRgb() {
  const roll = Math.random()
  for (let i = 0; i < STAR_PALETTE.length; i += 1) {
    if (roll < STAR_PALETTE[i].max) return STAR_PALETTE[i].rgb
  }
  return STAR_PALETTE[0].rgb
}

export function useStarfield(options = {}) {
  const { canvasRef, glowRef } = options
  let canvas = null
  let ctx = null
  let glow = null
  let dpr = 1
  let width = 0
  let height = 0
  let stars = []
  let shooting = []
  let phase = 0
  let rafId = 0
  let running = false
  let resizeTimer = 0
  let resizeObserver = null
  let motionQuery = null
  let reduced = false
  const pointer = { x: OFFSCREEN, y: OFFSCREEN, active: false }

  function buildStars() {
    // FR-BGD-002：min(round(W × H / 6200), 480)
    const count = Math.min(Math.round((width * height) / STAR_AREA), STAR_MAX)
    stars = new Array(count)
    for (let i = 0; i < count; i += 1) {
      const depth = Math.pow(Math.random(), 1.8)
      const x = Math.random() * width
      let y
      if (Math.random() < BAND_RATIO) {
        // 58% 沿银河带高斯分布：bandY = H×0.46 − (x/W−0.5)×H×0.34
        const bandY = height * BAND_CENTER - (x / width - 0.5) * height * BAND_SLOPE
        const gauss = (Math.random() + Math.random() + Math.random() - 1.5) / 1.5
        y = bandY + gauss * height * BAND_SIGMA
      } else {
        y = Math.random() * height
      }
      stars[i] = { x, y, depth, r: 0.3 + depth * 1.35, base: 0.18 + depth * 0.5,
        tw: Math.random() * Math.PI * 2, tws: 0.6 + Math.random() * 1.4,
        rgb: pickRgb(), flare: Math.random() < FLARE_RATIO }
    }
  }

  function resize() {
    if (!canvas || !ctx) return
    width = canvas.clientWidth
    height = canvas.clientHeight
    if (width <= 0 || height <= 0) return
    // §6.3.5 红线：width/height 取 clientWidth/clientHeight，DPR 交给 setTransform，
    // 否则 canvas 保持 300×150 固有尺寸，星点会挤在左上角。
    dpr = Math.min(window.devicePixelRatio || 1, DPR_CAP)
    canvas.width = Math.round(width * dpr)
    canvas.height = Math.round(height * dpr)
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    buildStars()
    if (reduced) drawStatic()
  }

  function scheduleResize() {
    window.clearTimeout(resizeTimer)
    resizeTimer = window.setTimeout(() => {
      resize()
      if (!reduced) ensureLoop()
    }, RESIZE_DEBOUNCE)
  }

  function paintFlare(star, x, y, alpha) {
    const len = 5 + star.depth * 9
    const flare = ctx.createLinearGradient(x - len, y, x + len, y)
    flare.addColorStop(0, 'rgba(' + FLARE_EDGE_RGB + ',0)')
    flare.addColorStop(0.5, 'rgba(' + FLARE_RGB + ',' + (alpha * 0.55).toFixed(3) + ')')
    flare.addColorStop(1, 'rgba(' + FLARE_EDGE_RGB + ',0)')
    ctx.strokeStyle = flare
    ctx.lineWidth = 0.9
    ctx.beginPath()
    ctx.moveTo(x - len, y)
    ctx.lineTo(x + len, y)
    ctx.moveTo(x, y - len * 0.8)
    ctx.lineTo(x, y + len * 0.8)
    ctx.stroke()
  }

  function paintStar(star, x, y, alpha) {
    ctx.beginPath()
    ctx.arc(x, y, star.r, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(' + star.rgb + ',' + alpha.toFixed(3) + ')'
    ctx.fill()
    if (star.flare) paintFlare(star, x, y, alpha)
  }

  /** FR-BGD-005：reduced-motion 下只渲染一帧静态画面 */
  function drawStatic() {
    if (!ctx) return
    ctx.clearRect(0, 0, width, height)
    for (let i = 0; i < stars.length; i += 1) {
      paintStar(stars[i], stars[i].x, stars[i].y, stars[i].base)
    }
  }

  function spawnShooting() {
    const fromLeft = Math.random() < 0.5
    shooting.push({
      x: fromLeft ? Math.random() * width * 0.5 : width * (0.5 + Math.random() * 0.5),
      y: Math.random() * height * 0.5, vx: (fromLeft ? 1 : -1) * (5 + Math.random() * 3),
      vy: 1.6 + Math.random() * 1.4, life: 0, max: SHOOT_LIFE_MIN + Math.random() * 40
    })
  }

  function paintShooting() {
    for (let i = shooting.length - 1; i >= 0; i -= 1) {
      const meteor = shooting[i]
      meteor.x += meteor.vx
      meteor.y += meteor.vy
      meteor.life += 1
      const fade = 1 - meteor.life / meteor.max
      if (fade <= 0) {
        shooting.splice(i, 1)
        continue
      }
      // 拖尾：速度 × 9 的线性渐变；头部 9px 径向光晕
      const tailX = meteor.x - meteor.vx * SHOOT_TRAIL_SCALE
      const tailY = meteor.y - meteor.vy * SHOOT_TRAIL_SCALE
      const trail = ctx.createLinearGradient(meteor.x, meteor.y, tailX, tailY)
      trail.addColorStop(0, 'rgba(' + SHOOT_HEAD_RGB + ',' + 0.85 * fade + ')')
      trail.addColorStop(1, 'rgba(' + SHOOT_TAIL_RGB + ',0)')
      ctx.beginPath()
      ctx.strokeStyle = trail
      ctx.lineWidth = 1.6
      ctx.lineCap = 'round'
      ctx.moveTo(meteor.x, meteor.y)
      ctx.lineTo(tailX, tailY)
      ctx.stroke()
      const head = ctx.createRadialGradient(meteor.x, meteor.y, 0, meteor.x, meteor.y, SHOOT_HEAD_RADIUS)
      head.addColorStop(0, 'rgba(255,255,255,' + (0.9 * fade).toFixed(3) + ')')
      head.addColorStop(1, 'rgba(150,210,255,0)')
      ctx.fillStyle = head
      ctx.beginPath()
      ctx.arc(meteor.x, meteor.y, SHOOT_HEAD_RADIUS, 0, Math.PI * 2)
      ctx.fill()
    }
  }

  function frame() {
    if (!running) return
    phase += FRAME_STEP
    ctx.clearRect(0, 0, width, height)
    for (let i = 0; i < stars.length; i += 1) {
      const star = stars[i]
      // FR-BGD-004：按深度产生视差（X ±26px，Y ±18px）
      const px = pointer.active ? pointer.x / width - 0.5 : 0
      const py = pointer.active ? pointer.y / height - 0.5 : 0
      const x = star.x + px * -PARALLAX_X * star.depth
      const y = star.y + py * -PARALLAX_Y * star.depth
      let alpha = star.base * (TWINKLE[0] + TWINKLE[1] * Math.sin(phase * star.tws + star.tw))
      // 距光标 161px 内提亮，最多 +0.5
      if (pointer.active) {
        const dx = x - pointer.x
        const dy = y - pointer.y
        const d2 = dx * dx + dy * dy
        if (d2 < POINTER_RADIUS_SQ) {
          alpha = Math.min(1, alpha + (1 - d2 / POINTER_RADIUS_SQ) * POINTER_LIGHT_BOOST)
        }
      }
      paintStar(star, x, y, alpha)
    }
    // FR-BGD-003：每帧 0.009 概率触发，同屏最多 3 条
    if (Math.random() < SHOOT_PROBABILITY && shooting.length < SHOOT_MAX) spawnShooting()
    paintShooting()
    rafId = window.requestAnimationFrame(frame)
  }

  function ensureLoop() {
    if (reduced || running || document.hidden) return
    running = true
    rafId = window.requestAnimationFrame(frame)
  }
  function stopLoop() {
    running = false
    window.cancelAnimationFrame(rafId)
    rafId = 0
  }
  function onPointerMove(event) {
    pointer.x = event.clientX
    pointer.y = event.clientY
    pointer.active = true
    if (glow) {
      glow.style.setProperty('--mx', pointer.x + 'px')
      glow.style.setProperty('--my', pointer.y + 'px')
      glow.style.opacity = '1'
    }
  }
  function onPointerLeave() {
    pointer.active = false
    pointer.x = OFFSCREEN
    pointer.y = OFFSCREEN
    // 移出视口时光晕淡出（transition: opacity var(--dur-glow)）
    if (glow) glow.style.opacity = '0'
  }
  function onTouchMove(event) {
    const touch = event.touches && event.touches[0]
    if (touch) onPointerMove({ clientX: touch.clientX, clientY: touch.clientY })
  }
  function onVisibilityChange() {
    if (document.hidden) stopLoop()
    else if (!reduced) ensureLoop()
  }
  function applyMotionPreference() {
    reduced = !!(motionQuery && motionQuery.matches)
    if (reduced) {
      stopLoop()
      drawStatic()
    } else {
      ensureLoop()
    }
  }
  onMounted(() => {
    canvas = canvasRef && canvasRef.value
    glow = glowRef && glowRef.value
    if (!canvas) return
    ctx = canvas.getContext('2d')
    if (!ctx) return
    motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')
    reduced = motionQuery.matches
    resize()
    window.requestAnimationFrame(() => {
      resize()
      applyMotionPreference()
    })
    window.addEventListener('resize', scheduleResize, { passive: true })
    window.addEventListener('mousemove', onPointerMove, { passive: true })
    window.addEventListener('touchmove', onTouchMove, { passive: true })
    window.addEventListener('mouseleave', onPointerLeave)
    document.addEventListener('visibilitychange', onVisibilityChange)
    if (motionQuery.addEventListener) motionQuery.addEventListener('change', applyMotionPreference)
    else if (motionQuery.addListener) motionQuery.addListener(applyMotionPreference)
    if (typeof window.ResizeObserver === 'function') {
      resizeObserver = new window.ResizeObserver(scheduleResize)
      resizeObserver.observe(canvas)
    }
  })

  onBeforeUnmount(() => {
    stopLoop()
    window.clearTimeout(resizeTimer)
    window.removeEventListener('resize', scheduleResize)
    window.removeEventListener('mousemove', onPointerMove)
    window.removeEventListener('touchmove', onTouchMove)
    window.removeEventListener('mouseleave', onPointerLeave)
    document.removeEventListener('visibilitychange', onVisibilityChange)
    if (resizeObserver) { resizeObserver.disconnect(); resizeObserver = null }
    if (motionQuery) {
      if (motionQuery.removeEventListener) motionQuery.removeEventListener('change', applyMotionPreference)
      else if (motionQuery.removeListener) motionQuery.removeListener(applyMotionPreference)
      motionQuery = null
    }
    stars = []; shooting = []; ctx = null; canvas = null; glow = null
  })

  return { resize, drawStatic }
}

export default useStarfield
