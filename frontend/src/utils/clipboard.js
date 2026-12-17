/**
 * 复制文本（FR-INV-003）
 *
 * 优先使用 navigator.clipboard（安全上下文 / HTTPS）；
 * 在 HTTP 非安全上下文下降级为 textarea + document.execCommand('copy')，
 * 两种方式都失败时返回 false，由调用方提示手动复制，不抛错。
 */

const CLIPBOARD_TIMEOUT = 800

/** 给可能挂起（权限弹窗未处理）的 Clipboard API 加超时，超时后走降级方案 */
function withTimeout(promise, ms) {
  return new Promise((resolveValue, rejectValue) => {
    const timer = window.setTimeout(() => rejectValue(new Error('clipboard timeout')), ms)
    promise.then(
      (value) => {
        window.clearTimeout(timer)
        resolveValue(value)
      },
      (error) => {
        window.clearTimeout(timer)
        rejectValue(error)
      }
    )
  })
}

export async function copyText(text) {
  const value = text === null || text === undefined ? '' : String(text)
  if (!value) return false

  if (typeof navigator !== 'undefined' && navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
    try {
      await withTimeout(navigator.clipboard.writeText(value), CLIPBOARD_TIMEOUT)
      return true
    } catch (error) {
      /* Clipboard API 被拒绝（非安全上下文 / 权限）时继续走降级方案 */
    }
  }

  try {
    const textarea = document.createElement('textarea')
    textarea.value = value
    textarea.setAttribute('readonly', '')
    textarea.style.position = 'fixed'
    textarea.style.top = '-1000px'
    textarea.style.left = '-1000px'
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.select()
    textarea.setSelectionRange(0, value.length)
    const ok = document.execCommand('copy')
    document.body.removeChild(textarea)
    return !!ok
  } catch (error) {
    return false
  }
}

export default copyText
