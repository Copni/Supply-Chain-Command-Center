/*
 * REST contract between the Vue front-end and the Spring Boot API.
 * Every JSON body sent or received by the front-end is described here.
 * docs/API_CONTRACT.md lists the endpoints that use these types.
 *
 * Conventions:
 *  - dates are ISO-8601 strings: "2027-01-20" (LocalDate) or
 *    "2027-01-20T14:30:00" (LocalDateTime);
 *  - money is a JSON number (BigDecimal serialised as a number);
 *  - enums use the exact Java enum names.
 */

// ---------------------------------------------------------------- enums

export type Role = 'ADMIN' | 'REGIONAL_PLANNER' | 'PHARMACIST' | 'QUALITY' | 'SUPPLIER' | 'PARTNER'
export type UserStatus = 'PENDING' | 'ACTIVE' | 'INACTIVE'
export type BatchStatus = 'AVAILABLE' | 'QUARANTINE' | 'EXPIRED' | 'RECALLED'
/** Computed by the backend for UC14 (BR3), by decreasing priority. */
export type StockLineStatus = 'QUARANTINED' | 'EXPIRED' | 'EXPIRING_SOON' | 'LOW_STOCK' | 'IN_STOCK'
export type MovementType = 'IN' | 'OUT' | 'ADJUSTMENT' | 'TRANSFER'
export type OrderType = 'PURCHASE' | 'TRANSFER' | 'RESTOCK'
export type OrderStatus = 'CREATED' | 'CONFIRMED' | 'IN_PROGRESS' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED'
export type ShipmentStatus = 'PLANNED' | 'IN_TRANSIT' | 'DELAYED' | 'DELIVERED' | 'CANCELLED'
export type TransportType = 'ROAD' | 'RAIL' | 'AIR' | 'SEA'
/** EXPIRY must be added to the Java AlertType enum (near-expiry alerts). */
export type AlertType = 'STOCK' | 'EXPIRY' | 'DELAY' | 'TEMPERATURE' | 'QUALITY' | 'RECALL'
export type AlertStatus = 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED' | 'DISMISSED'
export type RecallStatus = 'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
export type ClientType = 'PHARMACY' | 'HOSPITAL' | 'CLINIC'
export type SiteKind = 'DISTRIBUTION_CENTER' | 'CLIENT'
export type QualityIssueType = 'TEMPERATURE' | 'SUPPLIER_RETURN' | 'INSPECTION' | 'SITE_REPORT'
export type QualityDecision = 'QUARANTINE' | 'MONITORING' | 'RELEASE'
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'

// ---------------------------------------------------------------- errors

/** Single error format produced by the @RestControllerAdvice. */
export interface ApiErrorBody {
  timestamp: string
  status: number
  error: string
  /** Stable machine code, e.g. COLD_CHAIN_REQUIRED, BATCH_BLOCKED, VALIDATION_FAILED. */
  code: string
  /** Human-readable message, safe to display (no stack trace). */
  message: string
  path: string
  fieldErrors?: { field: string; message: string }[]
}

// ---------------------------------------------------------------- session

/** GET /api/me (already implemented in SessionController). */
export interface Me {
  id: number
  email: string
  role: Role
  siteId: number | null
  regionId: number | null
  supplierId: number | null
}

// ---------------------------------------------------------------- reference data (UC04)

export interface Region {
  id: number
  name: string
}

export interface Site {
  id: number
  name: string
  address: string | null
  postCode: string | null
  country: string | null
  active: boolean
  kind: SiteKind
  /** Only for kind = CLIENT. */
  clientType: ClientType | null
  /** Only for kind = DISTRIBUTION_CENTER. */
  capacity: number | null
  coldStorage: boolean | null
  regionId: number | null
  regionName: string | null
  lastSyncAt: string | null
}

export type SiteInput = Omit<Site, 'id' | 'regionName' | 'lastSyncAt'>

export interface Product {
  id: number
  name: string
  offCode: string | null
  temperatureSensitive: boolean
}

export type ProductInput = Omit<Product, 'id'>

export interface Batch {
  id: number
  /** Batch.name in the Java entity. */
  batchNumber: string
  offCode: string | null
  expiryDate: string
  status: BatchStatus
  productId: number
  productName: string
}

export type BatchInput = Omit<Batch, 'id' | 'productName'>

export interface Supplier {
  id: number
  name: string
  codeOff: string | null
  country: string | null
}

export type SupplierInput = Omit<Supplier, 'id'>

export interface TransportMode {
  id: number
  type: TransportType
  coldChain: boolean
}

export type TransportModeInput = Omit<TransportMode, 'id'>

// ---------------------------------------------------------------- users (UC02)

export interface User {
  version?: number
  id: number
  firstName: string
  lastName: string
  email: string
  phone: string | null
  role: Role
  status: UserStatus
  siteId: number | null
  siteName: string | null
  regionId: number | null
  regionName: string | null
  supplierId: number | null
  supplierName: string | null
  createdAt: string
  lastLogin: string | null
}

export interface UserInput {
  firstName: string
  lastName: string
  email: string
  phone: string | null
  role: Role
  siteId: number | null
  regionId: number | null
  supplierId: number | null
}

export interface UserCreateInput extends UserInput {
  /** Initial password; the backend stores its BCrypt hash only. */
  initialPassword: string
}

// ---------------------------------------------------------------- stock (UC14, UC03)

export interface StockLine {
  stockId: number
  siteId: number
  siteName: string
  batchId: number
  batchNumber: string
  productId: number
  productName: string
  /** Product.temperatureSensitive */
  coldChain: boolean
  expiryDate: string
  batchStatus: BatchStatus
  quantity: number
  reservedQuantity: number
  /** BR1: max(0, quantity - reservedQuantity), 0 if the batch is blocked. */
  available: number
  threshold: number | null
  /** BR3 */
  status: StockLineStatus
  lastUpdate: string | null
}

export interface SiteStockSummary {
  batchCount: number
  availableUnits: number
  expiringSoon: number
  expired: number
  lowStock: number
}

export interface SiteStock {
  siteId: number
  siteName: string
  lastSyncAt: string | null
  /** A4: lastSyncAt older than the configured freshness threshold. */
  stale: boolean
  summary: SiteStockSummary
  /** Sorted FEFO (BR2). */
  lines: StockLine[]
  incomingDeliveries: ShipmentSummary[]
}

export interface SiteStockFilters {
  productId?: number
  status?: StockLineStatus
  coldChain?: boolean
}

export interface StockMovement {
  id: number
  stockId: number
  type: MovementType
  /** Positive, except a negative ADJUSTMENT. */
  quantity: number
  reason: string | null
  date: string
  userName: string
}

export interface MovementInput {
  type: Exclude<MovementType, 'TRANSFER'>
  quantity: number
  reason: string | null
}

/** Receive a batch on a site that has no stock line for it yet. */
export interface NewStockLineInput {
  batchId: number
  quantity: number
  threshold: number | null
  reason: string | null
}

// ---------------------------------------------------------------- dashboard (UC08)

export interface DashboardStockItem {
  stockId: number
  siteId: number
  siteName: string
  batchNumber: string
  productName: string
  expiryDate: string
  available: number
  threshold: number | null
}

export interface Dashboard {
  /** "Network" for the Admin, the region name for a Regional Planner. */
  scope: string
  indicators: {
    lowStockLines: number
    expiringSoonBatches: number
    shipmentsInProgress: number
    openAlerts: number
  }
  lowStock: DashboardStockItem[]
  expiringSoon: DashboardStockItem[]
}

// ---------------------------------------------------------------- orders (UC06 + manual orders)

export interface OrderSummary {
  id: number
  number: string
  date: string
  wantedDate: string | null
  type: OrderType
  status: OrderStatus
  destinationSiteId: number
  destinationSiteName: string
  suppliers: { id: number; name: string }[]
  lineCount: number
  totalQuantity: number
}

export interface OrderLine {
  id: number
  productId: number
  productName: string
  temperatureSensitive: boolean
  quantity: number
  unitPrice: number | null
}

export interface OrderDetail extends OrderSummary {
  lines: OrderLine[]
  shipments: ShipmentSummary[]
}

export interface OrderInput {
  type: OrderType
  destinationSiteId: number
  wantedDate: string | null
  supplierIds: number[]
  lines: { productId: number; quantity: number; unitPrice: number | null }[]
}

// ---------------------------------------------------------------- shipments (UC07, UC09)

export interface ShipmentSummary {
  id: number
  number: string
  date: string | null
  estimatedArrival: string | null
  status: ShipmentStatus
  cost: number | null
  orderId: number
  orderNumber: string
  originSiteId: number | null
  originSiteName: string | null
  destinationSiteId: number
  destinationSiteName: string
  transportModeId: number
  transportType: TransportType
  coldChain: boolean
  lineCount: number
}

export interface ShipmentLine {
  id: number
  batchId: number
  batchNumber: string
  productName: string
  expiryDate: string
  quantity: number
}

export interface ShipmentDetail extends ShipmentSummary {
  lines: ShipmentLine[]
}

/** One FEFO pick: stock taken from a batch of the origin distribution center. */
export interface Allocation {
  productId: number
  productName: string
  batchId: number
  batchNumber: string
  expiryDate: string
  quantity: number
}

export interface TransportOption {
  transportModeId: number
  transportType: TransportType
  coldChain: boolean
  estimatedCost: number
  estimatedDelayHours: number
  /** false when the order needs the cold chain and this mode has none. */
  coldChainOK: boolean
  recommended: boolean
  /** Why this option scores the way it does (the rule must be explained). */
  explanation: string
}

/** GET /api/v1/orders/{id}/shipment-proposal: recommendation + FEFO allocation, nothing saved. */
export interface ShipmentProposal {
  orderId: number
  orderNumber: string
  destinationSiteId: number
  destinationSiteName: string
  requiresColdChain: boolean
  originSiteId: number | null
  originSiteName: string | null
  allocations: Allocation[]
  options: TransportOption[]
  recommendedTransportModeId: number | null
  /** Plain-language summary of the recommendation rule. */
  explanation: string
  /** Non-blocking issues, e.g. not enough stock for a product. */
  warnings: string[]
}

export interface ShipmentInput {
  orderId: number
  transportModeId: number
  departureDate: string
}

// ---------------------------------------------------------------- traceability and recall (UC11, UC12)

export interface TraceSite {
  siteId: number
  siteName: string
  kind: SiteKind
  country: string | null
  regionName: string | null
  quantityReceived: number
  currentQuantity: number
  lastReceptionDate: string | null
}

export interface BatchTrace {
  batchId: number
  batchNumber: string
  productName: string
  temperatureSensitive: boolean
  expiryDate: string
  status: BatchStatus
  sites: TraceSite[]
  shipments: ShipmentSummary[]
}

export interface Recall {
  id: number
  date: string
  reason: string
  status: RecallStatus
  batchId: number
  batchNumber: string
  productName: string
  triggeredByName: string
  affectedSiteCount: number
}

export interface RecallDetail extends Recall {
  affectedSites: TraceSite[]
  alertCount: number
}

export interface RecallInput {
  batchId: number
  reason: string
}

export interface QualityBatch {
  batchId: number
  batchNumber: string
  productName: string
  expiryDate: string
  status: BatchStatus
  siteCount: number
  totalQuantity: number
  lastDecision: QualityDecision | null
  lastDecisionAt: string | null
  lastComment: string | null
}

export interface QualityDecisionInput {
  issueType: QualityIssueType
  severity: Severity
  decision: QualityDecision
  comment: string
}

// ---------------------------------------------------------------- alerts (UC05)

export interface Alert {
  id: number
  type: AlertType
  date: string
  message: string
  status: AlertStatus
  siteId: number | null
  siteName: string | null
  stockId: number | null
  batchNumber: string | null
  shipmentId: number | null
  shipmentNumber: string | null
  recallId: number | null
}

// ---------------------------------------------------------------- audit and reports (F6)

export interface AuditLog {
  id: number
  date: string
  action: string
  details: string | null
  authorName: string
  targetName: string | null
}

/**
 * Legacy report "batches destroyed after expiry" (F6). One row per negative
 * ADJUSTMENT movement recorded on or after the batch expiry date, filtered on
 * the movement date (from/to inclusive), most recent first.
 */
export interface ExpiredBatchReportRow {
  batchNumber: string
  productName: string
  siteName: string
  expiryDate: string
  /** Units destroyed (positive). */
  quantity: number
  /** Date of the destruction movement. */
  disposedAt: string
}
