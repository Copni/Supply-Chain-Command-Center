/** Display label and colour tone for every enum value sent by the API. */
export type Tone = 'success' | 'warning' | 'danger' | 'info' | 'neutral' | 'accent'

export interface EnumLabel {
  label: string
  tone: Tone
}

const labels = {
  role: {
    ADMIN: { label: 'Administrator', tone: 'accent' },
    REGIONAL_PLANNER: { label: 'Regional planner', tone: 'info' },
    PHARMACIST: { label: 'Pharmacist', tone: 'success' },
    QUALITY: { label: 'Quality officer', tone: 'warning' },
    SUPPLIER: { label: 'Supplier', tone: 'neutral' },
    PARTNER: { label: 'Carrier partner', tone: 'neutral' },
  },
  userStatus: {
    ACTIVE: { label: 'Active', tone: 'success' },
    PENDING: { label: 'Pending', tone: 'warning' },
    INACTIVE: { label: 'Inactive', tone: 'neutral' },
  },
  batchStatus: {
    AVAILABLE: { label: 'Available', tone: 'success' },
    QUARANTINE: { label: 'Quarantine', tone: 'warning' },
    EXPIRED: { label: 'Expired', tone: 'danger' },
    RECALLED: { label: 'Recalled', tone: 'danger' },
  },
  stockLineStatus: {
    QUARANTINED: { label: 'Quarantined', tone: 'danger' },
    EXPIRED: { label: 'Expired', tone: 'danger' },
    EXPIRING_SOON: { label: 'Expiring soon', tone: 'warning' },
    LOW_STOCK: { label: 'Low stock', tone: 'warning' },
    IN_STOCK: { label: 'In stock', tone: 'success' },
  },
  movementType: {
    IN: { label: 'In', tone: 'success' },
    OUT: { label: 'Out', tone: 'info' },
    ADJUSTMENT: { label: 'Adjustment', tone: 'warning' },
    TRANSFER: { label: 'Transfer', tone: 'neutral' },
  },
  orderType: {
    PURCHASE: { label: 'Purchase', tone: 'neutral' },
    TRANSFER: { label: 'Transfer', tone: 'neutral' },
    RESTOCK: { label: 'Restock', tone: 'neutral' },
  },
  orderStatus: {
    CREATED: { label: 'Created', tone: 'neutral' },
    CONFIRMED: { label: 'Confirmed', tone: 'info' },
    IN_PROGRESS: { label: 'In progress', tone: 'info' },
    SHIPPED: { label: 'Shipped', tone: 'accent' },
    DELIVERED: { label: 'Delivered', tone: 'success' },
    CANCELLED: { label: 'Cancelled', tone: 'neutral' },
  },
  shipmentStatus: {
    PLANNED: { label: 'Planned', tone: 'neutral' },
    IN_TRANSIT: { label: 'In transit', tone: 'info' },
    DELAYED: { label: 'Delayed', tone: 'danger' },
    DELIVERED: { label: 'Delivered', tone: 'success' },
    CANCELLED: { label: 'Cancelled', tone: 'neutral' },
  },
  transportType: {
    ROAD: { label: 'Road', tone: 'neutral' },
    RAIL: { label: 'Rail', tone: 'neutral' },
    AIR: { label: 'Air', tone: 'neutral' },
    SEA: { label: 'Sea', tone: 'neutral' },
  },
  alertType: {
    STOCK: { label: 'Low stock', tone: 'warning' },
    EXPIRY: { label: 'Near expiry', tone: 'warning' },
    DELAY: { label: 'Delay', tone: 'info' },
    TEMPERATURE: { label: 'Temperature', tone: 'danger' },
    QUALITY: { label: 'Quality', tone: 'danger' },
    RECALL: { label: 'Recall', tone: 'danger' },
  },
  alertStatus: {
    OPEN: { label: 'Open', tone: 'danger' },
    ACKNOWLEDGED: { label: 'Acknowledged', tone: 'warning' },
    RESOLVED: { label: 'Resolved', tone: 'success' },
    DISMISSED: { label: 'Dismissed', tone: 'neutral' },
  },
  recallStatus: {
    DRAFT: { label: 'Draft', tone: 'neutral' },
    ACTIVE: { label: 'Active', tone: 'danger' },
    COMPLETED: { label: 'Completed', tone: 'success' },
    CANCELLED: { label: 'Cancelled', tone: 'neutral' },
  },
  clientType: {
    PHARMACY: { label: 'Pharmacy', tone: 'neutral' },
    HOSPITAL: { label: 'Hospital', tone: 'neutral' },
    CLINIC: { label: 'Clinic', tone: 'neutral' },
  },
  siteKind: {
    DISTRIBUTION_CENTER: { label: 'Distribution center', tone: 'accent' },
    CLIENT: { label: 'Client site', tone: 'neutral' },
  },
  qualityDecision: {
    QUARANTINE: { label: 'Quarantine', tone: 'danger' },
    MONITORING: { label: 'Monitoring', tone: 'warning' },
    RELEASE: { label: 'Release', tone: 'success' },
  },
  qualityIssueType: {
    TEMPERATURE: { label: 'Temperature excursion', tone: 'neutral' },
    SUPPLIER_RETURN: { label: 'Supplier return', tone: 'neutral' },
    INSPECTION: { label: 'Inspection finding', tone: 'neutral' },
    SITE_REPORT: { label: 'Report from a site', tone: 'neutral' },
  },
  severity: {
    LOW: { label: 'Low', tone: 'neutral' },
    MEDIUM: { label: 'Medium', tone: 'warning' },
    HIGH: { label: 'High', tone: 'danger' },
    CRITICAL: { label: 'Critical', tone: 'danger' },
  },
} satisfies Record<string, Record<string, EnumLabel>>

export type LabelKind = keyof typeof labels

export function enumLabel(kind: LabelKind, value: string | null | undefined): EnumLabel {
  if (!value) return { label: '—', tone: 'neutral' }
  const group = labels[kind] as Record<string, EnumLabel>
  return group[value] ?? { label: value, tone: 'neutral' }
}

/** Options for a <select>, in the order the enum is declared. */
export function enumOptions(kind: LabelKind): { value: string; label: string }[] {
  return Object.entries(labels[kind] as Record<string, EnumLabel>).map(([value, item]) => ({ value, label: item.label }))
}

export function transportLabel(type: string, coldChain: boolean): string {
  return `${enumLabel('transportType', type).label}${coldChain ? ' · refrigerated' : ''}`
}
