import { defineStore } from 'pinia'
import { authApi } from '@/api/auth'
import type { Me, Role } from '@/api/types'

export const useSessionStore = defineStore('session', {
  state: () => ({
    me: null as Me | null,
    /** True once the first /api/me check is done. */
    ready: false,
  }),
  getters: {
    signedIn: (state) => state.me !== null,
    role: (state): Role | null => state.me?.role ?? null,
  },
  actions: {
    async restore(): Promise<void> {
      try {
        this.me = await authApi.me()
      } catch {
        this.me = null
      } finally {
        this.ready = true
      }
    },
    async login(email: string, password: string): Promise<Me> {
      const me = await authApi.login(email, password)
      this.me = me
      this.ready = true
      return me
    },
    async logout(): Promise<void> {
      try {
        await authApi.logout()
      } finally {
        this.me = null
      }
    },
    clear(): void {
      this.me = null
    },
    hasRole(...roles: Role[]): boolean {
      return this.me !== null && roles.includes(this.me.role)
    },
  },
})
