/**
 * usePaneHeight —— 卡片面板高度驱动（FR-RSP-002 / FR-RSP-003）
 *
 * 两个面板绝对定位叠放在同一容器里，非活动面板 height:0 / overflow:hidden /
 * visibility:hidden（见 AuthCard.vue 与 spec §6.3.4），容器高度由本组合式函数
 * 按活动面板 offsetHeight 显式设置，从而让 0.32s 过渡平滑且卡片不出现滚动条。
 *
 * 量高时机（spec FR-RSP-002 硬性要求）：
 *   1. 初始化（onMounted + nextTick + rAF）
 *   2. activeKey 变化后（watch flush: 'post' + nextTick + rAF）
 *   3. window.resize
 *   4. document.fonts.ready（中文字体加载完成，RSK-04）
 * 额外增加 ResizeObserver 监听活动面板自身尺寸变化（文案换行、字体替换等）。
 */

import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

export function usePaneHeight(containerRef, activeKey) {
  const height = ref(null)
  let frameId = 0
  let resizeObserver = null
  let disposed = false

  function measure() {
    if (disposed) return
    const container = containerRef && containerRef.value
    if (!container) return
    const pane = container.querySelector('.pane.is-active')
    if (!pane) return
    const next = pane.offsetHeight
    if (next <= 0) return
    // 0.5px 容差：亚像素抖动不触发重排
    if (height.value !== null && Math.abs(next - height.value) < 0.5) return
    height.value = next
  }

  function schedule() {
    if (disposed) return
    if (frameId) window.cancelAnimationFrame(frameId)
    frameId = window.requestAnimationFrame(() => {
      frameId = 0
      measure()
    })
  }

  function measureAfterRender() {
    nextTick(() => schedule())
  }

  function observeActivePane() {
    if (typeof window.ResizeObserver !== 'function') return
    if (resizeObserver) {
      resizeObserver.disconnect()
      resizeObserver = null
    }
    const container = containerRef && containerRef.value
    const pane = container && container.querySelector('.pane.is-active')
    if (!pane) return
    resizeObserver = new window.ResizeObserver(schedule)
    resizeObserver.observe(pane)
  }

  function onResize() {
    schedule()
  }

  onMounted(() => {
    // 同步量一次：mounted 时 DOM 已可用，可避免首帧卡片塌陷
    measureAfterRender()
    measure()
    // 首次渲染后两拍再量一次，覆盖字体替换引起的行高变化
    window.requestAnimationFrame(() => {
      measureAfterRender()
      observeActivePane()
    })
    window.addEventListener('resize', onResize, { passive: true })

    if (document.fonts && typeof document.fonts.ready?.then === 'function') {
      document.fonts.ready.then(() => {
        schedule()
        observeActivePane()
      })
    }
  })

  watch(
    activeKey,
    () => {
      // 页签切换后先让 DOM 完成 class 切换，再在下一帧量取新面板高度
      measureAfterRender()
      nextTick(() => observeActivePane())
    },
    { flush: 'post' }
  )

  onBeforeUnmount(() => {
    disposed = true
    window.cancelAnimationFrame(frameId)
    frameId = 0
    window.removeEventListener('resize', onResize)
    if (resizeObserver) {
      resizeObserver.disconnect()
      resizeObserver = null
    }
  })

  return { height, measure: schedule }
}

export default usePaneHeight
