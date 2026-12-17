import { ElMessage, ElMessageBox } from 'element-plus'

/**
 * 管理端通用反馈工具
 * 所有 ElMessage / ElMessageBox 都携带深空主题 class（console-ui.css 中按
 * .mws-message / .mws-msgbox 作用域重绘），避免 Element Plus 默认浅色皮肤。
 */
export const TOAST_CLASS = 'mws-message mws-theme'
export const MSGBOX_CLASS = 'mws-msgbox mws-theme'

/** 轻提示 */
export function toast(message, type = 'success') {
  ElMessage({ message, type, customClass: TOAST_CLASS })
}

/** 二次确认；用户取消时 Promise reject（由调用方 catch 后直接 return） */
export function confirmAction(message, options = {}) {
  return ElMessageBox.confirm(message, options.title || '请确认', {
    confirmButtonText: options.confirmButtonText || '确定',
    cancelButtonText: options.cancelButtonText || '取消',
    type: options.type || 'warning',
    customClass: MSGBOX_CLASS
  })
}
