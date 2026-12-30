/*
 * In-memory fake of the Spring Boot API, used by `npm run dev:mock`.
 * It applies the same rules the Java services must apply (scope per role,
 * BR1-BR3 of UC14, FEFO, cold chain, blocked batches), so it doubles as an
 * executable description of the expected behaviour. It is never bundled
 * when VITE_USE_MOCKS is false.
 */
import { ApiError, type HttpMethod, type Query } from '../http'
import type {
  Alert,
  AlertStatus,
  AuditLog,
  Batch,
  BatchTrace,
  Dashboard,
  DashboardStockItem,
  ExpiredBatchReportRow,
  Me,
  MovementInput,
  NewStockLineInput,
  OrderDetail,
  OrderInput,
  OrderStatus,
  OrderSummary,
  QualityBatch,
  QualityDecisionInput,
  RecallDetail,
  Recall,
  RecallInput,
  RecallStatus,
  Role,
  ShipmentDetail,
  ShipmentInput,
  ShipmentProposal,
  ShipmentStatus,
  ShipmentSummary,
  Site,
  SiteInput,
  SiteStock,
  StockLine,
  StockLineStatus,
  StockMovement,
  TraceSite,
  TransportOption,
  User,
  UserCreateInput,
  UserInput,
} from '../types'
import {
  createDb,
  DEMO_PASSWORD,
  isoDate,
  type MAlert,
  type MBatch,
  type MOrder,
  type MRecall,
  type MShipment,
  type MSite,
  type MStock,
  type MUser,
} from './data'

const db = createDb()

/** UC14 parameters (configurable in application.properties on the Java side). */
const EXPIRING_SOON_DAYS = 30
const STALE_AFTER_HOURS = 24

// ---------------------------------------------------------------- helpers

const SESSION_KEY = 'scc-mock-session'
let currentUserId: number | null = readSession()

function readSession(): number | null {
  try {
    const value = sessionStorage.getItem(SESSION_KEY)
    return value ? Number(value) : null
  } catch {
    return null
  }
}

function writeSession(id: number | null): void {
  try {
    if (id === null) sessionStorage.removeItem(SESSION_KEY)
    else sessionStorage.setItem(SESSION_KEY, String(id))
  } catch {
    /* private mode: the session only lives in memory */
  }
}

const wait = (ms = 220) => new Promise((resolve) => setTimeout(resolve, ms))
const nowIso = () => new Date().toISOString().slice(0, 19)
const today = () => isoDate(0)
const daysUntil = (date: string) => Math.round((new Date(date).getTime() - new Date(today()).getTime()) / 86_400_000)
let nextId = 1000
const newId = () => ++nextId

const unauthenticated = () => new ApiError(401, 'UNAUTHENTICATED', 'Your session has expired. Please sign in again.')
const forbidden = (message = 'You are not authorised to perform this action.') => new ApiError(403, 'FORBIDDEN', message)
const notFound = (what: string) => new ApiError(404, 'NOT_FOUND', `${what} not found.`)
const invalid = (message: string, fieldErrors: { field: string; message: string }[] = []) =>
  new ApiError(400, 'VALIDATION_FAILED', message, fieldErrors)
const conflict = (code: string, message: string) => new ApiError(409, code, message)
const ruleBroken = (code: string, message: string) => new ApiError(422, code, message)

function current(): MUser {
  const user = db.users.find((candidate) => candidate.id === currentUserId)
  if (!user || !canSignIn(user)) throw unauthenticated()
  return user
}

function requireRole(...roles: Role[]): MUser {
  const user = current()
  if (!roles.includes(user.role)) throw forbidden()
  return user
}

function canSignIn(user: MUser): boolean {
  if (user.status !== 'ACTIVE') return false
  switch (user.role) {
    case 'ADMIN':
    case 'QUALITY':
      return true
    case 'PHARMACIST':
      return user.siteId !== null && !!findSite(user.siteId)?.active
    case 'REGIONAL_PLANNER':
      return user.regionId !== null
    case 'SUPPLIER':
    case 'PARTNER':
      return user.supplierId !== null
  }
}

function toMe(user: MUser): Me {
  return { id: user.id, email: user.email, role: user.role, siteId: user.siteId, regionId: user.regionId, supplierId: user.supplierId }
}

function audit(action: string, details: string, targetId: number | null = null): void {
  db.audit.unshift({ id: newId(), date: nowIso(), action, details, authorId: current().id, targetId })
}

function userName(id: number | null): string {
  const user = db.users.find((candidate) => candidate.id === id)
  return user ? `${user.firstName} ${user.lastName}` : 'Unknown user'
}

// ---------------------------------------------------------------- lookups

const findSite = (id: number) => db.sites.find((site) => site.id === id)
const findBatch = (id: number) => db.batches.find((batch) => batch.id === id)
const findProduct = (id: number) => db.products.find((product) => product.id === id)

function site(id: number): MSite {
  const found = findSite(id)
  if (!found) throw notFound('Site')
  return found
}

function batch(id: number): MBatch {
  const found = findBatch(id)
  if (!found) throw notFound('Batch')
  return found
}

function stock(id: number): MStock {
  const found = db.stocks.find((line) => line.id === id)
  if (!found) throw notFound('Stock line')
  return found
}

function order(id: number): MOrder {
  const found = db.orders.find((candidate) => candidate.id === id)
  if (!found) throw notFound('Order')
  return found
}

function shipment(id: number): MShipment {
  const found = db.shipments.find((candidate) => candidate.id === id)
  if (!found) throw notFound('Shipment')
  return found
}

function recall(id: number): MRecall {
  const found = db.recalls.find((candidate) => candidate.id === id)
  if (!found) throw notFound('Recall')
  return found
}

// ---------------------------------------------------------------- scope (BR5 and the S4 rules)

function canSeeSite(user: MUser, target: MSite): boolean {
  switch (user.role) {
    case 'ADMIN':
    case 'QUALITY':
      return true
    case 'PHARMACIST':
      return target.id === user.siteId
    case 'REGIONAL_PLANNER':
      return target.regionId === user.regionId
    default:
      return false
  }
}

function requireSite(siteId: number): MSite {
  const target = site(siteId)
  if (!canSeeSite(current(), target)) throw new ApiError(403, 'SITE_FORBIDDEN', 'You are not authorised to view this site.')
  return target
}

function canSeeOrder(user: MUser, target: MOrder): boolean {
  switch (user.role) {
    case 'ADMIN':
    case 'QUALITY':
      return true
    case 'REGIONAL_PLANNER':
      return findSite(target.destinationSiteId)?.regionId === user.regionId
    case 'PHARMACIST':
      return target.destinationSiteId === user.siteId
    case 'SUPPLIER':
    case 'PARTNER':
      return user.supplierId !== null && target.supplierIds.includes(user.supplierId)
  }
}

// ---------------------------------------------------------------- views

function siteView(target: MSite): Site {
  return {
    id: target.id,
    name: target.name,
    address: target.address,
    postCode: target.postCode,
    country: target.country,
    active: target.active,
    kind: target.dc ? 'DISTRIBUTION_CENTER' : 'CLIENT',
    clientType: target.client?.clientType ?? null,
    capacity: target.dc?.capacity ?? null,
    coldStorage: target.dc ? target.dc.coldStorage : null,
    regionId: target.regionId,
    regionName: db.regions.find((region) => region.id === target.regionId)?.name ?? null,
    lastSyncAt: target.lastSyncAt,
  }
}

function batchView(target: MBatch): Batch {
  return {
    id: target.id,
    batchNumber: target.name,
    offCode: target.offCode,
    expiryDate: target.expiryDate,
    status: target.status,
    productId: target.productId,
    productName: findProduct(target.productId)?.name ?? '',
  }
}

function isBlocked(target: MBatch): boolean {
  return target.status !== 'AVAILABLE' || daysUntil(target.expiryDate) < 0
}

/** BR1 and BR3 of UC14. */
function stockLineView(line: MStock): StockLine {
  const lineBatch = batch(line.batchId)
  const product = findProduct(lineBatch.productId)!
  const blocked = isBlocked(lineBatch)
  const available = blocked ? 0 : Math.max(0, line.quantity - line.reservedQuantity)
  let status: StockLineStatus = 'IN_STOCK'
  if (lineBatch.status === 'QUARANTINE' || lineBatch.status === 'RECALLED') status = 'QUARANTINED'
  else if (lineBatch.status === 'EXPIRED' || daysUntil(lineBatch.expiryDate) < 0) status = 'EXPIRED'
  else if (daysUntil(lineBatch.expiryDate) <= EXPIRING_SOON_DAYS) status = 'EXPIRING_SOON'
  else if (line.threshold !== null && available < line.threshold) status = 'LOW_STOCK'
  return {
    stockId: line.id,
    siteId: line.siteId,
    siteName: findSite(line.siteId)?.name ?? '',
    batchId: lineBatch.id,
    batchNumber: lineBatch.name,
    productId: product.id,
    productName: product.name,
    coldChain: product.temperatureSensitive,
    expiryDate: lineBatch.expiryDate,
    batchStatus: lineBatch.status,
    quantity: line.quantity,
    reservedQuantity: line.reservedQuantity,
    available,
    threshold: line.threshold,
    status,
    lastUpdate: line.lastUpdate,
  }
}

function isLow(view: StockLine): boolean {
  return view.threshold !== null && view.available < view.threshold && view.status !== 'QUARANTINED' && view.status !== 'EXPIRED'
}

function shipmentSummary(target: MShipment): ShipmentSummary {
  const parent = order(target.orderId)
  const mode = db.transportModes.find((candidate) => candidate.id === target.transportModeId)!
  return {
    id: target.id,
    number: target.number,
    date: target.date,
    estimatedArrival: target.estimatedArrival,
    status: target.status,
    cost: target.cost,
    orderId: parent.id,
    orderNumber: parent.number,
    originSiteId: target.originSiteId,
    originSiteName: target.originSiteId ? (findSite(target.originSiteId)?.name ?? null) : null,
    destinationSiteId: target.destinationSiteId,
    destinationSiteName: findSite(target.destinationSiteId)?.name ?? '',
    transportModeId: mode.id,
    transportType: mode.type,
    coldChain: mode.coldChain,
    lineCount: target.lines.length,
  }
}

function shipmentDetail(target: MShipment): ShipmentDetail {
  return {
    ...shipmentSummary(target),
    lines: target.lines.map((line) => {
      const lineBatch = batch(line.batchId)
      return {
        id: line.id,
        batchId: lineBatch.id,
        batchNumber: lineBatch.name,
        productName: findProduct(lineBatch.productId)?.name ?? '',
        expiryDate: lineBatch.expiryDate,
        quantity: line.quantity,
      }
    }),
  }
}

function orderSummary(target: MOrder): OrderSummary {
  return {
    id: target.id,
    number: target.number,
    date: target.date,
    wantedDate: target.wantedDate,
    type: target.type,
    status: target.status,
    destinationSiteId: target.destinationSiteId,
    destinationSiteName: findSite(target.destinationSiteId)?.name ?? '',
    suppliers: target.supplierIds.map((id) => ({ id, name: db.suppliers.find((supplier) => supplier.id === id)?.name ?? '' })),
    lineCount: target.lines.length,
    totalQuantity: target.lines.reduce((sum, line) => sum + line.quantity, 0),
  }
}

function orderDetail(target: MOrder): OrderDetail {
  const user = current()
  return {
    ...orderSummary(target),
    lines: target.lines.map((line) => {
      const product = findProduct(line.productId)!
      return {
        id: line.id,
        productId: product.id,
        productName: product.name,
        temperatureSensitive: product.temperatureSensitive,
        quantity: line.quantity,
        unitPrice: line.unitPrice,
      }
    }),
    shipments: db.shipments
      .filter((candidate) => candidate.orderId === target.id)
      .filter(() => user.role !== 'PHARMACIST' || target.destinationSiteId === user.siteId)
      .map(shipmentSummary),
  }
}

function userView(target: MUser): User {
  return {
    id: target.id,
    firstName: target.firstName,
    lastName: target.lastName,
    email: target.email,
    phone: target.phone,
    role: target.role,
    status: target.status,
    siteId: target.siteId,
    siteName: target.siteId ? (findSite(target.siteId)?.name ?? null) : null,
    regionId: target.regionId,
    regionName: target.regionId ? (db.regions.find((region) => region.id === target.regionId)?.name ?? null) : null,
    supplierId: target.supplierId,
    supplierName: target.supplierId ? (db.suppliers.find((supplier) => supplier.id === target.supplierId)?.name ?? null) : null,
    createdAt: target.createdAt,
    lastLogin: target.lastLogin,
  }
}

/** Sites that received the batch: every stock line of the batch, with its IN movements. */
function traceSites(batchId: number): TraceSite[] {
  return db.stocks
    .filter((line) => line.batchId === batchId)
    .map((line) => {
      const target = site(line.siteId)
      const receptions = db.movements.filter((movement) => movement.stockId === line.id && movement.type === 'IN')
      return {
        siteId: target.id,
        siteName: target.name,
        kind: target.dc ? ('DISTRIBUTION_CENTER' as const) : ('CLIENT' as const),
        country: target.country,
        regionName: db.regions.find((region) => region.id === target.regionId)?.name ?? null,
        quantityReceived: receptions.reduce((sum, movement) => sum + movement.quantity, 0),
        currentQuantity: line.quantity,
        lastReceptionDate: receptions.length ? receptions[receptions.length - 1].date.slice(0, 10) : null,
      }
    })
}

function recallView(target: MRecall): Recall {
  const recalled = batch(target.batchId)
  return {
    id: target.id,
    date: target.date,
    reason: target.reason,
    status: target.status,
    batchId: recalled.id,
    batchNumber: recalled.name,
    productName: findProduct(recalled.productId)?.name ?? '',
    triggeredByName: userName(target.triggeredById),
    affectedSiteCount: traceSites(recalled.id).length,
  }
}

function recallDetail(target: MRecall): RecallDetail {
  return {
    ...recallView(target),
    affectedSites: traceSites(target.batchId),
    alertCount: db.alerts.filter((alert) => alert.recallId === target.id).length,
  }
}

function alertView(target: MAlert): Alert {
  return {
    id: target.id,
    type: target.type,
    date: target.date,
    message: target.message,
    status: target.status,
    siteId: target.siteId,
    siteName: target.siteId ? (findSite(target.siteId)?.name ?? null) : null,
    stockId: target.stockId,
    batchNumber: target.batchId ? (findBatch(target.batchId)?.name ?? null) : null,
    shipmentId: target.shipmentId,
    shipmentNumber: target.shipmentId ? (db.shipments.find((item) => item.id === target.shipmentId)?.number ?? null) : null,
    recallId: target.recallId,
  }
}

function qualityBatchView(target: MBatch): QualityBatch {
  const lines = db.stocks.filter((line) => line.batchId === target.id)
  const decisions = db.qualityDecisions.filter((decision) => decision.batchId === target.id)
  const last = decisions[decisions.length - 1]
  return {
    batchId: target.id,
    batchNumber: target.name,
    productName: findProduct(target.productId)?.name ?? '',
    expiryDate: target.expiryDate,
    status: target.status,
    siteCount: lines.length,
    totalQuantity: lines.reduce((sum, line) => sum + line.quantity, 0),
    lastDecision: last?.decision ?? null,
    lastDecisionAt: last?.date ?? null,
    lastComment: last?.comment ?? null,
  }
}

function raiseAlert(alert: Omit<MAlert, 'id' | 'date' | 'status'>): void {
  db.alerts.unshift({ ...alert, id: newId(), date: nowIso(), status: 'OPEN' })
}

// ---------------------------------------------------------------- validation helpers

function required(fields: Record<string, unknown>): void {
  const errors = Object.entries(fields)
    .filter(([, value]) => value === undefined || value === null || (typeof value === 'string' && value.trim() === ''))
    .map(([field]) => ({ field, message: 'This field is required.' }))
  if (errors.length) throw invalid('Some required fields are missing.', errors)
}

function positiveInt(field: string, value: unknown): void {
  if (!Number.isInteger(value) || (value as number) <= 0) {
    throw invalid('Invalid quantity.', [{ field, message: 'Enter a whole number greater than 0.' }])
  }
}

function checkUserAssignment(input: UserInput): void {
  const errors: { field: string; message: string }[] = []
  if (input.role === 'PHARMACIST' && !input.siteId) errors.push({ field: 'siteId', message: 'A pharmacist needs a site.' })
  if (input.role === 'REGIONAL_PLANNER' && !input.regionId) errors.push({ field: 'regionId', message: 'A regional planner needs a region.' })
  if ((input.role === 'SUPPLIER' || input.role === 'PARTNER') && !input.supplierId) {
    errors.push({ field: 'supplierId', message: 'Choose the company this account represents.' })
  }
  if (errors.length) throw invalid('The account assignment does not match its role.', errors)
}

// ---------------------------------------------------------------- shipment rule (R1)

/** Planning parameters per transport mode; on the Java side they live in application.properties. */
const MODE_PARAMETERS: Record<number, { costPerKm: number; speedKmH: number; handlingHours: number }> = {
  1: { costPerKm: 1.8, speedKmH: 65, handlingHours: 6 },
  2: { costPerKm: 5.5, speedKmH: 500, handlingHours: 10 },
  3: { costPerKm: 1.1, speedKmH: 70, handlingHours: 4 },
  4: { costPerKm: 0.7, speedKmH: 45, handlingHours: 18 },
}

function distanceKm(from: MSite, to: MSite): number {
  return from.regionId === to.regionId ? 180 : 750
}

function buildProposal(target: MOrder): ShipmentProposal {
  const destination = site(target.destinationSiteId)
  const products = target.lines.map((line) => findProduct(line.productId)!)
  const requiresColdChain = products.some((product) => product.temperatureSensitive)

  const candidates = db.sites
    .filter((candidate) => candidate.dc && candidate.active && candidate.id !== destination.id)
    .filter((candidate) => !requiresColdChain || candidate.dc!.coldStorage)
    .sort((a, b) => distanceKm(a, destination) - distanceKm(b, destination))

  const warnings: string[] = []
  let origin: MSite | null = null
  let allocations: ShipmentProposal['allocations'] = []
  let bestShortfall = Number.POSITIVE_INFINITY

  // FEFO: in each candidate DC, take the usable batches closest to expiry first.
  for (const candidate of candidates) {
    const picks: ShipmentProposal['allocations'] = []
    let shortfall = 0
    for (const line of target.lines) {
      let remaining = line.quantity
      const usable = db.stocks
        .filter((stockLine) => stockLine.siteId === candidate.id)
        .map((stockLine) => ({ stockLine, stockBatch: batch(stockLine.batchId) }))
        .filter(({ stockBatch }) => stockBatch.productId === line.productId && !isBlocked(stockBatch))
        .sort((a, b) => a.stockBatch.expiryDate.localeCompare(b.stockBatch.expiryDate))
      for (const { stockLine, stockBatch } of usable) {
        if (remaining <= 0) break
        const free = stockLine.quantity - stockLine.reservedQuantity
        const quantity = Math.min(free, remaining)
        if (quantity <= 0) continue
        picks.push({
          productId: line.productId,
          productName: findProduct(line.productId)!.name,
          batchId: stockBatch.id,
          batchNumber: stockBatch.name,
          expiryDate: stockBatch.expiryDate,
          quantity,
        })
        remaining -= quantity
      }
      shortfall += remaining
    }
    if (shortfall < bestShortfall) {
      bestShortfall = shortfall
      origin = candidate
      allocations = picks
    }
    if (shortfall === 0) break
  }

  if (!origin) warnings.push(requiresColdChain ? 'No active distribution center with cold storage is available.' : 'No active distribution center is available.')
  else if (bestShortfall > 0) warnings.push(`Not enough usable stock at ${origin.name}: ${bestShortfall} unit(s) missing.`)

  const hoursLeft = target.wantedDate ? Math.max(0, daysUntil(target.wantedDate) * 24) : null
  const km = origin ? distanceKm(origin, destination) : 0

  const options: TransportOption[] = db.transportModes.map((mode) => {
    const parameters = MODE_PARAMETERS[mode.id] ?? { costPerKm: 1.5, speedKmH: 60, handlingHours: 8 }
    const estimatedCost = Math.round(km * parameters.costPerKm * 100) / 100
    const estimatedDelayHours = Math.round(km / parameters.speedKmH + parameters.handlingHours)
    const coldChainOK = !requiresColdChain || mode.coldChain
    const onTime = hoursLeft === null || estimatedDelayHours <= hoursLeft
    const parts = [`${km} km at ${parameters.costPerKm.toFixed(2)} €/km`, `about ${estimatedDelayHours} h door to door`]
    if (!coldChainOK) parts.push('excluded: the order contains temperature-sensitive products')
    else if (!onTime) parts.push('arrives after the wanted date')
    return { transportModeId: mode.id, transportType: mode.type, coldChain: mode.coldChain, estimatedCost, estimatedDelayHours, coldChainOK, recommended: false, explanation: parts.join(' · ') }
  })

  const eligible = options.filter((option) => option.coldChainOK)
  const onTime = eligible.filter((option) => hoursLeft === null || option.estimatedDelayHours <= hoursLeft)
  const pool = onTime.length ? onTime : eligible
  const best = [...pool].sort((a, b) => a.estimatedCost - b.estimatedCost || a.estimatedDelayHours - b.estimatedDelayHours)[0]
  if (best) best.recommended = true
  if (!onTime.length && eligible.length) warnings.push('No option arrives before the wanted date: the fastest compliant option is shown first.')

  return {
    orderId: target.id,
    orderNumber: target.number,
    destinationSiteId: destination.id,
    destinationSiteName: destination.name,
    requiresColdChain,
    originSiteId: origin?.id ?? null,
    originSiteName: origin?.name ?? null,
    allocations,
    options: [...options].sort((a, b) => Number(b.recommended) - Number(a.recommended) || a.estimatedCost - b.estimatedCost),
    recommendedTransportModeId: best?.transportModeId ?? null,
    explanation:
      'Rule: keep only modes that respect the cold chain when a product is temperature-sensitive, ' +
      'then keep those that arrive before the wanted date, then pick the cheapest (ties: fastest). ' +
      'Stock is taken FEFO from the nearest distribution center able to serve the order.',
    warnings,
  }
}

// ---------------------------------------------------------------- routes

type Handler = (params: string[], body: any, query: Query) => unknown
interface Route {
  method: HttpMethod
  pattern: RegExp
  handler: Handler
}

const routes: Route[] = []
const on = (method: HttpMethod, path: string, handler: Handler) =>
  routes.push({ method, pattern: new RegExp(`^${path.replace(/:\w+/g, '(\\d+)')}$`), handler })
const V1 = '/api/v1'
const num = (value: string) => Number(value)

// Session
on('GET', '/api/me', () => toMe(current()))

// UC04 reference data
on('GET', `${V1}/regions`, () => (current(), db.regions))
on('GET', `${V1}/sites`, (_p, _b, query) => {
  current()
  return db.sites
    .filter((target) => !query.kind || (query.kind === 'DISTRIBUTION_CENTER') === !!target.dc)
    .filter((target) => query.active === undefined || String(target.active) === String(query.active))
    .map(siteView)
})
on('GET', `${V1}/sites/:id`, ([id]) => (current(), siteView(site(num(id)))))
const saveSite = (target: MSite, input: SiteInput) => {
  required({ name: input.name, kind: input.kind, regionId: input.regionId })
  Object.assign(target, {
    name: input.name.trim(),
    address: input.address,
    postCode: input.postCode,
    country: input.country,
    active: input.active,
    regionId: input.regionId,
    dc: input.kind === 'DISTRIBUTION_CENTER' ? { capacity: input.capacity, coldStorage: !!input.coldStorage } : undefined,
    client: input.kind === 'CLIENT' ? { clientType: input.clientType ?? 'PHARMACY' } : undefined,
  })
  return siteView(target)
}
on('POST', `${V1}/sites`, (_p, input: SiteInput) => {
  requireRole('ADMIN')
  const created: MSite = { id: newId(), name: '', address: null, postCode: null, country: null, active: true, regionId: null, lastSyncAt: null }
  const view = saveSite(created, input)
  db.sites.push(created)
  audit('SITE_CREATED', `Site ${created.name}`)
  return view
})
on('PUT', `${V1}/sites/:id`, ([id], input: SiteInput) => {
  requireRole('ADMIN')
  const view = saveSite(site(num(id)), input)
  audit('SITE_UPDATED', `Site ${view.name}`)
  return view
})

on('GET', `${V1}/products`, () => (current(), db.products))
on('POST', `${V1}/products`, (_p, input) => {
  requireRole('ADMIN')
  required({ name: input.name })
  const created = { id: newId(), name: input.name.trim(), offCode: input.offCode || null, temperatureSensitive: !!input.temperatureSensitive }
  db.products.push(created)
  return created
})
on('PUT', `${V1}/products/:id`, ([id], input) => {
  requireRole('ADMIN')
  required({ name: input.name })
  const target = findProduct(num(id))
  if (!target) throw notFound('Product')
  Object.assign(target, { name: input.name.trim(), offCode: input.offCode || null, temperatureSensitive: !!input.temperatureSensitive })
  return target
})

on('GET', `${V1}/batches`, (_p, _b, query) => {
  current()
  const text = String(query.number ?? '').toLowerCase()
  return db.batches
    .filter((target) => !query.productId || target.productId === Number(query.productId))
    .filter((target) => !query.status || target.status === query.status)
    .filter((target) => !text || target.name.toLowerCase().includes(text))
    .map(batchView)
})
const saveBatch = (target: MBatch, input: any) => {
  required({ batchNumber: input.batchNumber, expiryDate: input.expiryDate, productId: input.productId })
  const duplicate = db.batches.find((other) => other.name === input.batchNumber.trim() && other.id !== target.id)
  if (duplicate) throw conflict('DUPLICATE_BATCH', `Batch ${input.batchNumber} already exists.`)
  Object.assign(target, { name: input.batchNumber.trim(), offCode: input.offCode || null, expiryDate: input.expiryDate, status: input.status ?? 'AVAILABLE', productId: Number(input.productId) })
  return batchView(target)
}
on('POST', `${V1}/batches`, (_p, input) => {
  requireRole('ADMIN')
  const created: MBatch = { id: newId(), name: '', offCode: null, expiryDate: today(), status: 'AVAILABLE', productId: 0 }
  const view = saveBatch(created, input)
  db.batches.push(created)
  return view
})
on('PUT', `${V1}/batches/:id`, ([id], input) => (requireRole('ADMIN'), saveBatch(batch(num(id)), input)))

on('GET', `${V1}/suppliers`, () => (current(), db.suppliers))
on('POST', `${V1}/suppliers`, (_p, input) => {
  requireRole('ADMIN')
  required({ name: input.name })
  const created = { id: newId(), name: input.name.trim(), codeOff: input.codeOff || null, country: input.country || null }
  db.suppliers.push(created)
  return created
})
on('PUT', `${V1}/suppliers/:id`, ([id], input) => {
  requireRole('ADMIN')
  required({ name: input.name })
  const target = db.suppliers.find((supplier) => supplier.id === num(id))
  if (!target) throw notFound('Supplier')
  Object.assign(target, { name: input.name.trim(), codeOff: input.codeOff || null, country: input.country || null })
  return target
})

on('GET', `${V1}/transport-modes`, () => (current(), db.transportModes))
on('POST', `${V1}/transport-modes`, (_p, input) => {
  requireRole('ADMIN')
  required({ type: input.type })
  const created = { id: newId(), type: input.type, coldChain: !!input.coldChain }
  db.transportModes.push(created)
  return created
})
on('PUT', `${V1}/transport-modes/:id`, ([id], input) => {
  requireRole('ADMIN')
  const target = db.transportModes.find((mode) => mode.id === num(id))
  if (!target) throw notFound('Transport mode')
  Object.assign(target, { type: input.type, coldChain: !!input.coldChain })
  return target
})

// UC02 users
on('GET', `${V1}/users`, (_p, _b, query) => {
  requireRole('ADMIN')
  const text = String(query.q ?? '').toLowerCase()
  return db.users
    .filter((target) => !query.role || target.role === query.role)
    .filter((target) => !query.status || target.status === query.status)
    .filter((target) => !text || `${target.firstName} ${target.lastName} ${target.email}`.toLowerCase().includes(text))
    .map(userView)
})
const saveUser = (target: MUser, input: UserInput) => {
  required({ firstName: input.firstName, lastName: input.lastName, email: input.email, role: input.role })
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(input.email)) throw invalid('Invalid email.', [{ field: 'email', message: 'Enter a valid email address.' }])
  const duplicate = db.users.find((other) => other.email.toLowerCase() === input.email.toLowerCase() && other.id !== target.id)
  if (duplicate) throw conflict('EMAIL_TAKEN', 'An account already uses this email.')
  checkUserAssignment(input)
  Object.assign(target, {
    firstName: input.firstName.trim(),
    lastName: input.lastName.trim(),
    email: input.email.trim().toLowerCase(),
    phone: input.phone || null,
    role: input.role,
    siteId: input.role === 'PHARMACIST' || input.role === 'REGIONAL_PLANNER' ? input.siteId : null,
    regionId: input.role === 'REGIONAL_PLANNER' ? input.regionId : null,
    supplierId: input.role === 'SUPPLIER' || input.role === 'PARTNER' ? input.supplierId : null,
  })
  return userView(target)
}
on('POST', `${V1}/users`, (_p, input: UserCreateInput) => {
  requireRole('ADMIN')
  if (!input.initialPassword || input.initialPassword.length < 12) {
    throw invalid('The password is too short.', [{ field: 'initialPassword', message: 'Use at least 12 characters.' }])
  }
  const created: MUser = { id: newId(), firstName: '', lastName: '', email: '', phone: null, role: input.role, status: 'ACTIVE', siteId: null, regionId: null, supplierId: null, createdAt: nowIso(), lastLogin: null }
  const view = saveUser(created, input)
  db.users.push(created)
  audit('USER_CREATED', `${input.role} account ${created.email}`, created.id)
  return view
})
on('PUT', `${V1}/users/:id`, ([id], input: UserInput) => {
  requireRole('ADMIN')
  const target = db.users.find((user) => user.id === num(id))
  if (!target) throw notFound('User')
  const view = saveUser(target, input)
  audit('USER_UPDATED', `Account ${target.email}`, target.id)
  return view
})
on('POST', `${V1}/users/:id/deactivate`, ([id]) => {
  const admin = requireRole('ADMIN')
  const target = db.users.find((user) => user.id === num(id))
  if (!target) throw notFound('User')
  if (target.id === admin.id) throw ruleBroken('SELF_DEACTIVATION', 'You cannot deactivate your own account.')
  const activeAdmins = db.users.filter((user) => user.role === 'ADMIN' && user.status === 'ACTIVE')
  if (target.role === 'ADMIN' && activeAdmins.length <= 1) throw ruleBroken('LAST_ADMIN', 'At least one active administrator must remain.')
  target.status = 'INACTIVE'
  audit('USER_DEACTIVATED', `Account ${target.email}`, target.id)
  return userView(target)
})
on('POST', `${V1}/users/:id/reactivate`, ([id]) => {
  requireRole('ADMIN')
  const target = db.users.find((user) => user.id === num(id))
  if (!target) throw notFound('User')
  target.status = 'ACTIVE'
  audit('USER_REACTIVATED', `Account ${target.email}`, target.id)
  return userView(target)
})
on('POST', `${V1}/users/:id/reset-password`, ([id], body) => {
  requireRole('ADMIN')
  const target = db.users.find((user) => user.id === num(id))
  if (!target) throw notFound('User')
  if (!body.newPassword || body.newPassword.length < 12) {
    throw invalid('The password is too short.', [{ field: 'newPassword', message: 'Use at least 12 characters.' }])
  }
  audit('PASSWORD_RESET', `Account ${target.email}`, target.id)
  return undefined
})

// UC14 and UC03 stock
on('GET', `${V1}/sites/:id/stock`, ([id], _b, query): SiteStock => {
  const target = requireSite(num(id))
  const all = db.stocks.filter((line) => line.siteId === target.id).map(stockLineView)
  const lines = all
    .filter((line) => !query.productId || line.productId === Number(query.productId))
    .filter((line) => !query.status || line.status === query.status)
    .filter((line) => query.coldChain === undefined || String(line.coldChain) === String(query.coldChain))
    .sort((a, b) => a.expiryDate.localeCompare(b.expiryDate))
  const stale = !target.lastSyncAt || Date.now() - new Date(target.lastSyncAt).getTime() > STALE_AFTER_HOURS * 3_600_000
  return {
    siteId: target.id,
    siteName: target.name,
    lastSyncAt: target.lastSyncAt,
    stale,
    summary: {
      batchCount: all.length,
      availableUnits: all.reduce((sum, line) => sum + line.available, 0),
      expiringSoon: all.filter((line) => line.status === 'EXPIRING_SOON').length,
      expired: all.filter((line) => line.status === 'EXPIRED').length,
      lowStock: all.filter(isLow).length,
    },
    lines,
    incomingDeliveries: db.shipments
      .filter((item) => item.destinationSiteId === target.id && ['PLANNED', 'IN_TRANSIT', 'DELAYED'].includes(item.status))
      .map(shipmentSummary),
  }
})
on('GET', `${V1}/stocks/:id`, ([id]) => {
  const line = stock(num(id))
  requireSite(line.siteId)
  return stockLineView(line)
})
on('GET', `${V1}/stocks/:id/movements`, ([id]): StockMovement[] => {
  const line = stock(num(id))
  requireSite(line.siteId)
  return db.movements
    .filter((movement) => movement.stockId === line.id)
    .sort((a, b) => b.date.localeCompare(a.date))
    .map((movement) => ({ id: movement.id, stockId: movement.stockId, type: movement.type, quantity: movement.quantity, reason: movement.reason, date: movement.date, userName: userName(movement.userId) }))
})
on('POST', `${V1}/stocks/:id/movements`, ([id], input: MovementInput): StockMovement => {
  const user = requireRole('ADMIN', 'PHARMACIST')
  const line = stock(num(id))
  requireSite(line.siteId)
  required({ type: input.type, quantity: input.quantity })
  if (input.type === 'ADJUSTMENT') {
    if (!Number.isInteger(input.quantity) || input.quantity === 0) {
      throw invalid('Invalid quantity.', [{ field: 'quantity', message: 'Enter a non-zero whole number (negative to remove units).' }])
    }
    if (!input.reason?.trim()) throw invalid('A reason is required.', [{ field: 'reason', message: 'Explain the adjustment.' }])
  } else {
    positiveInt('quantity', input.quantity)
  }
  const lineBatch = batch(line.batchId)
  const delta = input.type === 'OUT' ? -input.quantity : input.quantity
  if (input.type === 'OUT' && isBlocked(lineBatch)) {
    throw ruleBroken('BATCH_BLOCKED', `Batch ${lineBatch.name} is ${lineBatch.status.toLowerCase()} or expired: it cannot leave the stock.`)
  }
  if (line.quantity + delta < line.reservedQuantity) {
    throw ruleBroken('INSUFFICIENT_STOCK', `Only ${line.quantity - line.reservedQuantity} unit(s) can be removed from this line.`)
  }
  line.quantity += delta
  line.lastUpdate = nowIso()
  const created = { id: newId(), stockId: line.id, userId: user.id, type: input.type, quantity: input.quantity, reason: input.reason?.trim() || null, date: nowIso(), shipmentId: null }
  db.movements.push(created)
  audit(`STOCK_${input.type}`, `Stock #${line.id} ${lineBatch.name}: ${delta > 0 ? '+' : ''}${delta}${created.reason ? ` (${created.reason})` : ''}`)
  return { id: created.id, stockId: line.id, type: created.type, quantity: created.quantity, reason: created.reason, date: created.date, userName: userName(user.id) }
})
on('POST', `${V1}/sites/:id/stock`, ([id], input: NewStockLineInput) => {
  const user = requireRole('ADMIN', 'PHARMACIST')
  const target = requireSite(num(id))
  required({ batchId: input.batchId, quantity: input.quantity })
  positiveInt('quantity', input.quantity)
  const lineBatch = batch(Number(input.batchId))
  if (db.stocks.some((line) => line.siteId === target.id && line.batchId === lineBatch.id)) {
    throw conflict('STOCK_LINE_EXISTS', `${target.name} already has a stock line for ${lineBatch.name}: add a movement to it instead.`)
  }
  const line: MStock = { id: newId(), siteId: target.id, batchId: lineBatch.id, quantity: input.quantity, reservedQuantity: 0, threshold: input.threshold, lastUpdate: nowIso() }
  db.stocks.push(line)
  db.movements.push({ id: newId(), stockId: line.id, userId: user.id, type: 'IN', quantity: input.quantity, reason: input.reason?.trim() || 'Reception', date: nowIso(), shipmentId: null })
  audit('STOCK_IN', `New stock line ${lineBatch.name} at ${target.name}: +${input.quantity}`)
  return stockLineView(line)
})

// UC08 dashboard
on('GET', `${V1}/dashboard`, (): Dashboard => {
  const user = requireRole('ADMIN', 'REGIONAL_PLANNER')
  const inScope = (siteId: number) => user.role === 'ADMIN' || findSite(siteId)?.regionId === user.regionId
  const lines = db.stocks.filter((line) => inScope(line.siteId)).map(stockLineView)
  const toItem = (line: StockLine): DashboardStockItem => ({ stockId: line.stockId, siteId: line.siteId, siteName: line.siteName, batchNumber: line.batchNumber, productName: line.productName, expiryDate: line.expiryDate, available: line.available, threshold: line.threshold })
  const low = lines.filter(isLow)
  const expiring = lines.filter((line) => line.status === 'EXPIRING_SOON').sort((a, b) => a.expiryDate.localeCompare(b.expiryDate))
  return {
    scope: user.role === 'ADMIN' ? 'Network' : `Region ${db.regions.find((region) => region.id === user.regionId)?.name ?? ''}`,
    indicators: {
      lowStockLines: low.length,
      expiringSoonBatches: new Set(expiring.map((line) => line.batchId)).size,
      shipmentsInProgress: db.shipments.filter((item) => ['PLANNED', 'IN_TRANSIT', 'DELAYED'].includes(item.status) && inScope(item.destinationSiteId)).length,
      openAlerts: db.alerts.filter((alert) => alert.status === 'OPEN' && (user.role === 'ADMIN' || alert.recipientIds.includes(user.id))).length,
    },
    lowStock: low.map(toItem),
    expiringSoon: expiring.map(toItem),
  }
})

// UC06 orders and manual orders
on('GET', `${V1}/orders`, (_p, _b, query) => {
  const user = current()
  return db.orders
    .filter((target) => canSeeOrder(user, target))
    .filter((target) => !query.status || target.status === query.status)
    .filter((target) => !query.siteId || target.destinationSiteId === Number(query.siteId))
    .sort((a, b) => b.date.localeCompare(a.date))
    .map(orderSummary)
})
on('GET', `${V1}/orders/:id`, ([id]) => {
  const target = order(num(id))
  if (!canSeeOrder(current(), target)) throw forbidden('You are not authorised to view this order.')
  return orderDetail(target)
})
on('POST', `${V1}/orders`, (_p, input: OrderInput) => {
  const user = requireRole('ADMIN', 'REGIONAL_PLANNER')
  required({ type: input.type, destinationSiteId: input.destinationSiteId })
  const destination = site(Number(input.destinationSiteId))
  if (user.role === 'REGIONAL_PLANNER' && destination.regionId !== user.regionId) throw forbidden('This site is outside your region.')
  if (!input.lines?.length) throw invalid('Add at least one product.', [{ field: 'lines', message: 'Add at least one product.' }])
  input.lines.forEach((line, index) => {
    if (!findProduct(Number(line.productId))) throw invalid('Unknown product.', [{ field: `lines[${index}].productId`, message: 'Choose a product.' }])
    positiveInt(`lines[${index}].quantity`, line.quantity)
  })
  const id = newId()
  const created: MOrder = {
    id,
    number: `ORD-${new Date().getFullYear()}-${String(id).padStart(4, '0')}`,
    date: today(),
    wantedDate: input.wantedDate || null,
    type: input.type,
    status: 'CREATED',
    destinationSiteId: destination.id,
    supplierIds: input.supplierIds ?? [],
    lines: input.lines.map((line) => ({ id: newId(), productId: Number(line.productId), quantity: line.quantity, unitPrice: line.unitPrice ?? null })),
  }
  db.orders.push(created)
  audit('ORDER_CREATED', `Order ${created.number} for ${destination.name}`)
  return orderDetail(created)
})
const ORDER_TRANSITIONS: Record<OrderStatus, OrderStatus[]> = {
  CREATED: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['CANCELLED'],
  IN_PROGRESS: ['CANCELLED'],
  SHIPPED: [],
  DELIVERED: [],
  CANCELLED: [],
}
on('PATCH', `${V1}/orders/:id/status`, ([id], body: { status: OrderStatus }) => {
  requireRole('ADMIN', 'REGIONAL_PLANNER')
  const target = order(num(id))
  if (!canSeeOrder(current(), target)) throw forbidden()
  if (!ORDER_TRANSITIONS[target.status].includes(body.status)) {
    throw ruleBroken('INVALID_TRANSITION', `An order cannot go from ${target.status} to ${body.status}.`)
  }
  if (body.status === 'CANCELLED' && db.shipments.some((item) => item.orderId === target.id && item.status !== 'CANCELLED')) {
    throw ruleBroken('ORDER_HAS_SHIPMENT', 'Cancel the shipment of this order first.')
  }
  target.status = body.status
  audit('ORDER_STATUS', `Order ${target.number} → ${body.status}`)
  return orderDetail(target)
})

// UC07 and UC09 shipments
const canSeeShipment = (user: MUser, target: MShipment) => {
  const parent = order(target.orderId)
  if (user.role === 'PHARMACIST') return target.destinationSiteId === user.siteId
  return canSeeOrder(user, parent)
}
on('GET', `${V1}/shipments`, (_p, _b, query) => {
  const user = current()
  return db.shipments
    .filter((target) => canSeeShipment(user, target))
    .filter((target) => !query.status || target.status === query.status)
    .filter((target) => !query.siteId || target.destinationSiteId === Number(query.siteId))
    .filter((target) => !query.orderId || target.orderId === Number(query.orderId))
    .sort((a, b) => (b.date ?? '').localeCompare(a.date ?? ''))
    .map(shipmentSummary)
})
on('GET', `${V1}/shipments/:id`, ([id]) => {
  const target = shipment(num(id))
  if (!canSeeShipment(current(), target)) throw forbidden('You are not authorised to view this shipment.')
  return shipmentDetail(target)
})
on('GET', `${V1}/orders/:id/shipment-proposal`, ([id]) => {
  requireRole('ADMIN', 'REGIONAL_PLANNER')
  const target = order(num(id))
  if (!canSeeOrder(current(), target)) throw forbidden()
  if (!['CONFIRMED', 'IN_PROGRESS'].includes(target.status)) {
    throw ruleBroken('ORDER_NOT_PLANNABLE', `Order ${target.number} is ${target.status.toLowerCase()}: only a confirmed order can be shipped.`)
  }
  return buildProposal(target)
})
on('POST', `${V1}/shipments`, (_p, input: ShipmentInput) => {
  requireRole('ADMIN', 'REGIONAL_PLANNER')
  required({ orderId: input.orderId, transportModeId: input.transportModeId, departureDate: input.departureDate })
  const target = order(Number(input.orderId))
  if (!canSeeOrder(current(), target)) throw forbidden()
  if (!['CONFIRMED', 'IN_PROGRESS'].includes(target.status)) throw ruleBroken('ORDER_NOT_PLANNABLE', 'Only a confirmed order can be shipped.')
  const proposal = buildProposal(target)
  const mode = db.transportModes.find((candidate) => candidate.id === Number(input.transportModeId))
  if (!mode) throw invalid('Unknown transport mode.', [{ field: 'transportModeId', message: 'Choose a transport mode.' }])
  if (proposal.requiresColdChain && !mode.coldChain) {
    throw ruleBroken('COLD_CHAIN_REQUIRED', 'This order contains temperature-sensitive products: choose a refrigerated transport mode.')
  }
  if (!proposal.originSiteId || !proposal.allocations.length) throw ruleBroken('NO_STOCK', 'No usable stock is available for this order.')
  const option = proposal.options.find((candidate) => candidate.transportModeId === mode.id)!
  const departure = new Date(input.departureDate)
  const arrival = new Date(departure.getTime() + option.estimatedDelayHours * 3_600_000)
  const id = newId()
  const created: MShipment = {
    id,
    number: `SHP-${new Date().getFullYear()}-${String(id).padStart(4, '0')}`,
    date: input.departureDate,
    estimatedArrival: arrival.toISOString().slice(0, 19),
    status: 'PLANNED',
    cost: option.estimatedCost,
    orderId: target.id,
    originSiteId: proposal.originSiteId,
    destinationSiteId: target.destinationSiteId,
    transportModeId: mode.id,
    lines: proposal.allocations.map((allocation) => ({ id: newId(), batchId: allocation.batchId, quantity: allocation.quantity })),
  }
  // Reserve the picked quantities at the origin until departure.
  for (const line of created.lines) {
    const origin = db.stocks.find((stockLine) => stockLine.siteId === created.originSiteId && stockLine.batchId === line.batchId)
    if (origin) origin.reservedQuantity += line.quantity
  }
  db.shipments.push(created)
  target.status = 'IN_PROGRESS'
  audit('SHIPMENT_PLANNED', `${created.number} for order ${target.number} (${mode.type}${mode.coldChain ? ', cold chain' : ''})`)
  return shipmentDetail(created)
})
const SHIPMENT_TRANSITIONS: Record<ShipmentStatus, ShipmentStatus[]> = {
  PLANNED: ['IN_TRANSIT', 'CANCELLED'],
  IN_TRANSIT: ['DELAYED', 'DELIVERED'],
  DELAYED: ['IN_TRANSIT', 'DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
}
on('PATCH', `${V1}/shipments/:id/status`, ([id], body: { status: ShipmentStatus }) => {
  const user = requireRole('ADMIN', 'REGIONAL_PLANNER')
  const target = shipment(num(id))
  if (!canSeeShipment(user, target)) throw forbidden()
  if (!SHIPMENT_TRANSITIONS[target.status].includes(body.status)) {
    throw ruleBroken('INVALID_TRANSITION', `A shipment cannot go from ${target.status} to ${body.status}.`)
  }
  const parent = order(target.orderId)
  const originLine = (batchId: number) => db.stocks.find((line) => line.siteId === target.originSiteId && line.batchId === batchId)
  if (body.status === 'IN_TRANSIT' && target.status === 'PLANNED') {
    for (const line of target.lines) {
      const origin = originLine(line.batchId)
      if (!origin) continue
      origin.reservedQuantity = Math.max(0, origin.reservedQuantity - line.quantity)
      origin.quantity -= line.quantity
      db.movements.push({ id: newId(), stockId: origin.id, userId: user.id, type: 'OUT', quantity: line.quantity, reason: `Shipment ${target.number}`, date: nowIso(), shipmentId: target.id })
    }
    parent.status = 'SHIPPED'
  }
  if (body.status === 'CANCELLED') {
    for (const line of target.lines) {
      const origin = originLine(line.batchId)
      if (origin) origin.reservedQuantity = Math.max(0, origin.reservedQuantity - line.quantity)
    }
    parent.status = 'CONFIRMED'
  }
  if (body.status === 'DELIVERED') {
    for (const line of target.lines) {
      let destination = db.stocks.find((stockLine) => stockLine.siteId === target.destinationSiteId && stockLine.batchId === line.batchId)
      if (!destination) {
        destination = { id: newId(), siteId: target.destinationSiteId, batchId: line.batchId, quantity: 0, reservedQuantity: 0, threshold: null, lastUpdate: null }
        db.stocks.push(destination)
      }
      destination.quantity += line.quantity
      destination.lastUpdate = nowIso()
      db.movements.push({ id: newId(), stockId: destination.id, userId: user.id, type: 'IN', quantity: line.quantity, reason: `Shipment ${target.number}`, date: nowIso(), shipmentId: target.id })
    }
    parent.status = 'DELIVERED'
  }
  if (body.status === 'DELAYED') {
    raiseAlert({ type: 'DELAY', message: `Shipment ${target.number} to ${findSite(target.destinationSiteId)?.name} is delayed.`, stockId: null, shipmentId: target.id, recallId: null, siteId: target.destinationSiteId, batchId: null, recipientIds: db.users.filter((candidate) => candidate.role === 'ADMIN' || candidate.siteId === target.destinationSiteId).map((candidate) => candidate.id) })
  }
  target.status = body.status
  audit('SHIPMENT_STATUS', `${target.number} → ${body.status}`)
  return shipmentDetail(target)
})
on('GET', `${V1}/sites/:id/incoming-deliveries`, ([id]) => {
  const target = requireSite(num(id))
  return db.shipments
    .filter((item) => item.destinationSiteId === target.id && ['PLANNED', 'IN_TRANSIT', 'DELAYED'].includes(item.status))
    .sort((a, b) => (a.estimatedArrival ?? '').localeCompare(b.estimatedArrival ?? ''))
    .map(shipmentSummary)
})

// UC11 traceability and recall
on('GET', `${V1}/batches/trace`, (_p, _b, query): BatchTrace => {
  requireRole('ADMIN', 'QUALITY', 'REGIONAL_PLANNER')
  const number = String(query.number ?? '').trim().toLowerCase()
  if (!number) throw invalid('Enter a batch number.', [{ field: 'number', message: 'Enter a batch number.' }])
  const target = db.batches.find((candidate) => candidate.name.toLowerCase() === number)
  if (!target) throw notFound(`Batch ${query.number}`)
  const product = findProduct(target.productId)!
  return {
    batchId: target.id,
    batchNumber: target.name,
    productName: product.name,
    temperatureSensitive: product.temperatureSensitive,
    expiryDate: target.expiryDate,
    status: target.status,
    sites: traceSites(target.id),
    shipments: db.shipments.filter((item) => item.lines.some((line) => line.batchId === target.id)).map(shipmentSummary),
  }
})
on('GET', `${V1}/recalls`, () => {
  requireRole('ADMIN', 'QUALITY')
  return [...db.recalls].sort((a, b) => b.date.localeCompare(a.date)).map(recallView)
})
on('GET', `${V1}/recalls/:id`, ([id]) => (requireRole('ADMIN', 'QUALITY'), recallDetail(recall(num(id)))))
on('POST', `${V1}/recalls`, (_p, input: RecallInput) => {
  const user = requireRole('QUALITY')
  required({ batchId: input.batchId, reason: input.reason })
  if (input.reason.trim().length < 10) throw invalid('The reason is too short.', [{ field: 'reason', message: 'Describe the reason in at least 10 characters.' }])
  const target = batch(Number(input.batchId))
  if (db.recalls.some((item) => item.batchId === target.id && (item.status === 'ACTIVE' || item.status === 'DRAFT'))) {
    throw conflict('RECALL_ALREADY_ACTIVE', `Batch ${target.name} already has an active recall.`)
  }
  const created: MRecall = { id: newId(), date: nowIso(), reason: input.reason.trim(), status: 'ACTIVE', batchId: target.id, triggeredById: user.id }
  db.recalls.push(created)
  target.status = 'RECALLED'
  const affected = traceSites(target.id)
  for (const affectedSite of affected) {
    const line = db.stocks.find((stockLine) => stockLine.siteId === affectedSite.siteId && stockLine.batchId === target.id)
    raiseAlert({
      type: 'RECALL',
      message: `Recall of ${target.name}: quarantine all units and return them to the distribution center.`,
      stockId: line?.id ?? null,
      shipmentId: null,
      recallId: created.id,
      siteId: affectedSite.siteId,
      batchId: target.id,
      recipientIds: db.users.filter((candidate) => candidate.role === 'ADMIN' || candidate.role === 'QUALITY' || candidate.siteId === affectedSite.siteId).map((candidate) => candidate.id),
    })
  }
  audit('RECALL_TRIGGERED', `Recall #${created.id} on ${target.name}, ${affected.length} site(s) notified`)
  return recallDetail(created)
})
on('PATCH', `${V1}/recalls/:id/status`, ([id], body: { status: RecallStatus }) => {
  requireRole('QUALITY')
  const target = recall(num(id))
  if (target.status !== 'ACTIVE' || !['COMPLETED', 'CANCELLED'].includes(body.status)) {
    throw ruleBroken('INVALID_TRANSITION', `A recall cannot go from ${target.status} to ${body.status}.`)
  }
  target.status = body.status
  if (body.status === 'CANCELLED') batch(target.batchId).status = 'QUARANTINE'
  audit('RECALL_STATUS', `Recall #${target.id} → ${body.status}`)
  return recallDetail(target)
})

// UC12 quality
on('GET', `${V1}/quality/batches`, () => {
  requireRole('ADMIN', 'QUALITY')
  const watched = new Set(db.qualityDecisions.map((decision) => decision.batchId))
  return db.batches.filter((target) => target.status === 'QUARANTINE' || watched.has(target.id)).map(qualityBatchView)
})
on('POST', `${V1}/batches/:id/quality-decisions`, ([id], input: QualityDecisionInput) => {
  requireRole('QUALITY')
  required({ issueType: input.issueType, severity: input.severity, decision: input.decision, comment: input.comment })
  const target = batch(num(id))
  if (target.status === 'RECALLED') throw conflict('BATCH_RECALLED', `Batch ${target.name} is already recalled.`)
  if (input.decision === 'RELEASE' && target.status !== 'QUARANTINE') {
    throw ruleBroken('NOT_IN_QUARANTINE', `Batch ${target.name} is not in quarantine.`)
  }
  if (input.decision === 'QUARANTINE') target.status = 'QUARANTINE'
  if (input.decision === 'RELEASE') target.status = daysUntil(target.expiryDate) < 0 ? 'EXPIRED' : 'AVAILABLE'
  db.qualityDecisions.push({ batchId: target.id, decision: input.decision, comment: input.comment.trim(), date: nowIso() })
  const sitesWithBatch = db.stocks.filter((line) => line.batchId === target.id).map((line) => line.siteId)
  raiseAlert({
    type: 'QUALITY',
    message: `${target.name}: ${input.decision.toLowerCase()} decision (${input.issueType.toLowerCase().replace('_', ' ')}, ${input.severity.toLowerCase()}). ${input.comment.trim()}`,
    stockId: null,
    shipmentId: null,
    recallId: null,
    siteId: null,
    batchId: target.id,
    recipientIds: db.users.filter((candidate) => candidate.role === 'ADMIN' || candidate.role === 'QUALITY' || (candidate.siteId !== null && sitesWithBatch.includes(candidate.siteId))).map((candidate) => candidate.id),
  })
  audit(`QUALITY_${input.decision}`, `${target.name}: ${input.issueType} (${input.severity}) ${input.comment.trim()}`)
  return qualityBatchView(target)
})

// UC05 alerts
on('GET', `${V1}/alerts`, (_p, _b, query) => {
  const user = current()
  if (query.scope === 'all' && user.role !== 'ADMIN') throw forbidden('Only an administrator can see every alert.')
  return db.alerts
    .filter((alert) => query.scope === 'all' || alert.recipientIds.includes(user.id))
    .filter((alert) => !query.status || alert.status === query.status)
    .filter((alert) => !query.type || alert.type === query.type)
    .sort((a, b) => b.date.localeCompare(a.date))
    .map(alertView)
})
on('PATCH', `${V1}/alerts/:id/status`, ([id], body: { status: AlertStatus }) => {
  const user = current()
  const target = db.alerts.find((alert) => alert.id === num(id))
  if (!target) throw notFound('Alert')
  if (user.role !== 'ADMIN' && !target.recipientIds.includes(user.id)) throw forbidden()
  target.status = body.status
  audit('ALERT_STATUS', `Alert #${target.id} → ${body.status}`)
  return alertView(target)
})

// Audit and F6 reports
on('GET', `${V1}/audit-logs`, (_p, _b, query): AuditLog[] => {
  requireRole('ADMIN')
  return db.audit.slice(0, Number(query.limit ?? 200)).map((entry) => ({
    id: entry.id,
    date: entry.date,
    action: entry.action,
    details: entry.details,
    authorName: userName(entry.authorId),
    targetName: entry.targetId ? userName(entry.targetId) : null,
  }))
})
on('GET', `${V1}/reports/expired-batches`, (_p, _b, query): ExpiredBatchReportRow[] => {
  requireRole('ADMIN', 'QUALITY')
  const from = String(query.from ?? '0000-01-01')
  const to = String(query.to ?? '9999-12-31')
  // A destruction is a negative ADJUSTMENT recorded on or after the batch expiry date.
  return db.movements
    .filter((movement) => movement.type === 'ADJUSTMENT' && movement.quantity < 0)
    .map((movement) => {
      const line = stock(movement.stockId)
      return { movement, line, lineBatch: batch(line.batchId) }
    })
    .filter(({ movement, lineBatch }) => movement.date.slice(0, 10) >= lineBatch.expiryDate)
    .filter(({ movement }) => movement.date.slice(0, 10) >= from && movement.date.slice(0, 10) <= to)
    .sort((a, b) => b.movement.date.localeCompare(a.movement.date))
    .map(({ movement, line, lineBatch }) => ({
      batchNumber: lineBatch.name,
      productName: findProduct(lineBatch.productId)?.name ?? '',
      siteName: findSite(line.siteId)?.name ?? '',
      expiryDate: lineBatch.expiryDate,
      quantity: -movement.quantity,
      disposedAt: movement.date,
    }))
})

// ---------------------------------------------------------------- entry points

export async function mockRequest<T>(method: HttpMethod, path: string, body: unknown, query?: Query): Promise<T> {
  await wait()
  for (const route of routes) {
    if (route.method !== method) continue
    const match = route.pattern.exec(path)
    if (match) {
      // Clone so that views never hand out live references to the mock store.
      const result = route.handler(match.slice(1), body ?? {}, query ?? {})
      return (result === undefined ? undefined : structuredClone(result)) as T
    }
  }
  throw new ApiError(404, 'NO_ROUTE', `Mock API: no handler for ${method} ${path}.`)
}

export async function mockLogin(email: string, password: string): Promise<Me> {
  await wait(400)
  const user = db.users.find((candidate) => candidate.email.toLowerCase() === email.trim().toLowerCase())
  if (!user || password !== DEMO_PASSWORD || !canSignIn(user)) {
    throw new ApiError(401, 'BAD_CREDENTIALS', 'Wrong email or password, or the account is not active.')
  }
  currentUserId = user.id
  writeSession(user.id)
  user.lastLogin = nowIso()
  return toMe(user)
}

export async function mockLogout(): Promise<void> {
  await wait(100)
  currentUserId = null
  writeSession(null)
}

/** Demo accounts shown on the sign-in page in mock mode. */
export const mockAccounts = db.users
  .filter((user) => user.status === 'ACTIVE')
  .map((user) => ({ email: user.email, role: user.role }))
