import { http } from './http'
import type {
  Alert,
  AlertStatus,
  AlertType,
  AuditLog,
  Batch,
  BatchInput,
  BatchTrace,
  Dashboard,
  ExpiredBatchReportRow,
  MovementInput,
  NewStockLineInput,
  OrderDetail,
  OrderInput,
  OrderStatus,
  OrderSummary,
  Product,
  ProductInput,
  QualityBatch,
  QualityDecisionInput,
  Recall,
  RecallDetail,
  RecallInput,
  RecallStatus,
  Region,
  Role,
  ShipmentDetail,
  ShipmentInput,
  ShipmentProposal,
  ShipmentStatus,
  ShipmentSummary,
  Site,
  SiteInput,
  SiteStock,
  SiteStockFilters,
  StockLine,
  StockMovement,
  Supplier,
  SupplierInput,
  TransportMode,
  TransportModeInput,
  User,
  UserCreateInput,
  UserInput,
  UserStatus,
} from './types'

const V1 = '/api/v1'

// UC04 Manage Data (Dev A). Reads are open to every signed-in role (drop-down lists).
export const referenceApi = {
  regions: () => http.get<Region[]>(`${V1}/regions`),

  sites: (query?: { kind?: 'DISTRIBUTION_CENTER' | 'CLIENT'; active?: boolean }) => http.get<Site[]>(`${V1}/sites`, query),
  site: (id: number) => http.get<Site>(`${V1}/sites/${id}`),
  createSite: (input: SiteInput) => http.post<Site>(`${V1}/sites`, input),
  updateSite: (id: number, input: SiteInput) => http.put<Site>(`${V1}/sites/${id}`, input),

  products: () => http.get<Product[]>(`${V1}/products`),
  createProduct: (input: ProductInput) => http.post<Product>(`${V1}/products`, input),
  updateProduct: (id: number, input: ProductInput) => http.put<Product>(`${V1}/products/${id}`, input),

  batches: (query?: { productId?: number; status?: string; number?: string }) => http.get<Batch[]>(`${V1}/batches`, query),
  createBatch: (input: BatchInput) => http.post<Batch>(`${V1}/batches`, input),
  updateBatch: (id: number, input: BatchInput) => http.put<Batch>(`${V1}/batches/${id}`, input),

  suppliers: () => http.get<Supplier[]>(`${V1}/suppliers`),
  createSupplier: (input: SupplierInput) => http.post<Supplier>(`${V1}/suppliers`, input),
  updateSupplier: (id: number, input: SupplierInput) => http.put<Supplier>(`${V1}/suppliers/${id}`, input),

  transportModes: () => http.get<TransportMode[]>(`${V1}/transport-modes`),
  createTransportMode: (input: TransportModeInput) => http.post<TransportMode>(`${V1}/transport-modes`, input),
  updateTransportMode: (id: number, input: TransportModeInput) =>
    http.put<TransportMode>(`${V1}/transport-modes/${id}`, input),
}

// UC02 Manage Users (Dev A). Admin only.
export const usersApi = {
  list: (query?: { role?: Role; status?: UserStatus; q?: string }) => http.get<User[]>(`${V1}/users`, query),
  create: (input: UserCreateInput) => http.post<User>(`${V1}/users`, input),
  update: (id: number, input: UserInput & { version?: number }) => http.put<User>(`${V1}/users/${id}`, input),
  deactivate: (user: User, reason: string) =>
    http.post<User>(`${V1}/users/${user.id}/deactivate`, { version: user.version, reason }),
  reactivate: (user: User) => http.post<User>(`${V1}/users/${user.id}/reactivate`, { version: user.version }),
  resetPassword: (user: User, newPassword: string) =>
    http.post<void>(`${V1}/users/${user.id}/reset-password`, { newPassword, version: user.version }),
}

// UC14 View Site Stock and UC03 Manage Stock (Dev B).
export const stockApi = {
  siteStock: (siteId: number, filters: SiteStockFilters = {}) =>
    http.get<SiteStock>(`${V1}/sites/${siteId}/stock`, { ...filters }),
  line: (stockId: number) => http.get<StockLine>(`${V1}/stocks/${stockId}`),
  movements: (stockId: number) => http.get<StockMovement[]>(`${V1}/stocks/${stockId}/movements`),
  addMovement: (stockId: number, input: MovementInput) =>
    http.post<StockMovement>(`${V1}/stocks/${stockId}/movements`, input),
  addLine: (siteId: number, input: NewStockLineInput) => http.post<StockLine>(`${V1}/sites/${siteId}/stock`, input),
}

// UC08 View Dashboard, reduced to 4 indicators (Dev A). Admin and Regional Planner.
export const dashboardApi = {
  get: () => http.get<Dashboard>(`${V1}/dashboard`),
}

// UC06 View Orders (Dev A) and manual orders "CMD" (Dev B).
export const ordersApi = {
  list: (query?: { status?: OrderStatus; siteId?: number }) => http.get<OrderSummary[]>(`${V1}/orders`, query),
  get: (id: number) => http.get<OrderDetail>(`${V1}/orders/${id}`),
  create: (input: OrderInput) => http.post<OrderDetail>(`${V1}/orders`, input),
  setStatus: (id: number, status: OrderStatus) => http.patch<OrderDetail>(`${V1}/orders/${id}/status`, { status }),
}

// UC07 Manage Shipment and UC09 View Incoming Deliveries (Dev C).
export const shipmentsApi = {
  list: (query?: { status?: ShipmentStatus; siteId?: number; orderId?: number }) =>
    http.get<ShipmentSummary[]>(`${V1}/shipments`, query),
  get: (id: number) => http.get<ShipmentDetail>(`${V1}/shipments/${id}`),
  proposal: (orderId: number) => http.get<ShipmentProposal>(`${V1}/orders/${orderId}/shipment-proposal`),
  create: (input: ShipmentInput) => http.post<ShipmentDetail>(`${V1}/shipments`, input),
  setStatus: (id: number, status: ShipmentStatus) => http.patch<ShipmentDetail>(`${V1}/shipments/${id}/status`, { status }),
  incoming: (siteId: number) => http.get<ShipmentSummary[]>(`${V1}/sites/${siteId}/incoming-deliveries`),
}

// UC11 Trigger Network-Wide Recall and batch traceability (Dev D).
export const traceApi = {
  trace: (batchNumber: string) => http.get<BatchTrace>(`${V1}/batches/trace`, { number: batchNumber }),
}

export const recallsApi = {
  list: () => http.get<Recall[]>(`${V1}/recalls`),
  get: (id: number) => http.get<RecallDetail>(`${V1}/recalls/${id}`),
  create: (input: RecallInput) => http.post<RecallDetail>(`${V1}/recalls`, input),
  setStatus: (id: number, status: RecallStatus) => http.patch<RecallDetail>(`${V1}/recalls/${id}/status`, { status }),
}

// UC12 Handle Quality Issue (Dev D).
export const qualityApi = {
  watchedBatches: () => http.get<QualityBatch[]>(`${V1}/quality/batches`),
  decide: (batchId: number, input: QualityDecisionInput) =>
    http.post<QualityBatch>(`${V1}/batches/${batchId}/quality-decisions`, input),
}

// UC05 Manage Alerts, reduced (Dev D).
export const alertsApi = {
  /** scope=mine: alerts addressed to the current user; scope=all: Admin only. */
  list: (query?: { scope?: 'mine' | 'all'; status?: AlertStatus; type?: AlertType }) =>
    http.get<Alert[]>(`${V1}/alerts`, query),
  setStatus: (id: number, status: AlertStatus) => http.patch<Alert>(`${V1}/alerts/${id}/status`, { status }),
}

// Audit trail (Dev D) and F6 legacy reports (Dev B).
export const auditApi = {
  list: (query?: { limit?: number }) => http.get<AuditLog[]>(`${V1}/audit-logs`, query),
}

export const reportsApi = {
  expiredBatches: (query: { from?: string; to?: string }) =>
    http.get<ExpiredBatchReportRow[]>(`${V1}/reports/expired-batches`, query),
}
