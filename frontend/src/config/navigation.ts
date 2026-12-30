import type { Role } from '@/api/types'
import type { IconName } from '@/components/icons'

export interface NavItem {
  label: string
  to: string
  icon: IconName
  roles: Role[]
}

export interface NavSection {
  title: string
  items: NavItem[]
}

const ALL: Role[] = ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST', 'QUALITY', 'SUPPLIER', 'PARTNER']

export const navigation: NavSection[] = [
  {
    title: 'Overview',
    items: [
      { label: 'Dashboard', to: '/dashboard', icon: 'gauge', roles: ['ADMIN', 'REGIONAL_PLANNER'] },
      { label: 'Alerts', to: '/alerts', icon: 'bell', roles: ALL },
    ],
  },
  {
    title: 'Stock',
    items: [
      { label: 'Site stock', to: '/stock', icon: 'boxes', roles: ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST', 'QUALITY'] },
      { label: 'Incoming deliveries', to: '/deliveries', icon: 'inbox', roles: ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST'] },
    ],
  },
  {
    title: 'Logistics',
    items: [
      { label: 'Orders', to: '/orders', icon: 'clipboard', roles: ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST', 'SUPPLIER', 'PARTNER'] },
      { label: 'Shipments', to: '/shipments', icon: 'truck', roles: ['ADMIN', 'REGIONAL_PLANNER', 'SUPPLIER', 'PARTNER'] },
    ],
  },
  {
    title: 'Quality',
    items: [
      { label: 'Batch traceability', to: '/traceability', icon: 'route', roles: ['ADMIN', 'QUALITY', 'REGIONAL_PLANNER'] },
      { label: 'Quality issues', to: '/quality', icon: 'shield', roles: ['ADMIN', 'QUALITY'] },
      { label: 'Recalls', to: '/recalls', icon: 'siren', roles: ['ADMIN', 'QUALITY'] },
    ],
  },
  {
    title: 'Administration',
    items: [
      { label: 'Users', to: '/admin/users', icon: 'users', roles: ['ADMIN'] },
      { label: 'Reference data', to: '/admin/reference', icon: 'database', roles: ['ADMIN'] },
      { label: 'Compliance reports', to: '/reports', icon: 'file', roles: ['ADMIN', 'QUALITY'] },
      { label: 'Audit trail', to: '/admin/audit', icon: 'history', roles: ['ADMIN'] },
    ],
  },
]

/** Landing page after sign-in, per role. */
export function homeFor(role: Role): string {
  switch (role) {
    case 'ADMIN':
    case 'REGIONAL_PLANNER':
      return '/dashboard'
    case 'PHARMACIST':
      return '/stock'
    case 'QUALITY':
      return '/traceability'
    case 'SUPPLIER':
    case 'PARTNER':
      return '/orders'
  }
}
