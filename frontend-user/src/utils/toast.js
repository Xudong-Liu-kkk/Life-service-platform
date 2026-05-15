let timer = null

export function toast(message, fallback = '操作完成') {
  const text = message == null ? '' : String(message).trim()
  showNativeToast(text || fallback)
}

export function errorToast(error, fallback = '操作失败') {
  const message = error && typeof error === 'object' ? error.message : error
  toast(message, fallback)
}

function showNativeToast(message) {
  if (typeof document === 'undefined') return

  let el = document.querySelector('.app-toast')
  if (!el) {
    el = document.createElement('div')
    el.className = 'app-toast'
    document.body.appendChild(el)
  }

  el.textContent = message
  el.classList.add('show')

  if (timer) clearTimeout(timer)
  timer = setTimeout(() => {
    el.classList.remove('show')
  }, 2000)
}
