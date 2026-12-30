import { defineStore } from 'pinia'
import { referenceApi } from '@/api/endpoints'
import type { Batch, Product, Region, Site, Supplier, TransportMode } from '@/api/types'

/**
 * Cached reference lists used by drop-downs. `refresh()` is called after the
 * administrator changes reference data (UC04).
 */
export const useReferenceStore = defineStore('reference', {
  state: () => ({
    regions: null as Region[] | null,
    sites: null as Site[] | null,
    products: null as Product[] | null,
    batches: null as Batch[] | null,
    suppliers: null as Supplier[] | null,
    transportModes: null as TransportMode[] | null,
  }),
  getters: {
    siteName: (state) => (id: number | null | undefined) => state.sites?.find((site) => site.id === id)?.name ?? '—',
    distributionCenters: (state) => (state.sites ?? []).filter((site) => site.kind === 'DISTRIBUTION_CENTER'),
  },
  actions: {
    async loadRegions() {
      return (this.regions ??= await referenceApi.regions())
    },
    async loadSites() {
      return (this.sites ??= await referenceApi.sites())
    },
    async loadProducts() {
      return (this.products ??= await referenceApi.products())
    },
    async loadBatches() {
      return (this.batches ??= await referenceApi.batches())
    },
    async loadSuppliers() {
      return (this.suppliers ??= await referenceApi.suppliers())
    },
    async loadTransportModes() {
      return (this.transportModes ??= await referenceApi.transportModes())
    },
    refresh() {
      this.$reset()
    },
  },
})
