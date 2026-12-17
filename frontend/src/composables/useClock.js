/**
 * useClock —— 左栏时钟（FR-WTH-002）
 *
 * 展示本地时间 HH:mm 与日期「M月D日 周X」，每 20 秒刷新一次。
 * 组件卸载时清理定时器。
 */

import { onBeforeUnmount, onMounted, ref } from 'vue'

const WEEK_LABELS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const REFRESH_INTERVAL = 20000

function pad(value) {
  return value < 10 ? '0' + value : String(value)
}

export function useClock(intervalMs = REFRESH_INTERVAL) {
  const time = ref('--:--')
  const date = ref('--')

  let timer = 0

  function tick() {
    const now = new Date()
    time.value = pad(now.getHours()) + ':' + pad(now.getMinutes())
    date.value = now.getMonth() + 1 + '月' + now.getDate() + '日 ' + WEEK_LABELS[now.getDay()]
  }

  onMounted(() => {
    tick()
    timer = window.setInterval(tick, intervalMs)
  })

  onBeforeUnmount(() => {
    window.clearInterval(timer)
    timer = 0
  })

  return { time, date }
}

export default useClock
