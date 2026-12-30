import { defineStore } from 'pinia'

export interface Toast {
  id: number
  kind: 'success' | 'error' | 'info'
  message: string
}

let counter = 0

export const useToastStore = defineStore('toast', {
  state: () => ({ toasts: [] as Toast[] }),
  actions: {
    push(kind: Toast['kind'], message: string, timeout = 4500) {
      const id = ++counter
      this.toasts.push({ id, kind, message })
      window.setTimeout(() => this.dismiss(id), timeout)
    },
    success(message: string) {
      this.push('success', message)
    },
    error(message: string) {
      this.push('error', message, 7000)
    },
    info(message: string) {
      this.push('info', message)
    },
    dismiss(id: number) {
      this.toasts = this.toasts.filter((toast) => toast.id !== id)
    },
  },
})
