/*
 * Fictional in-memory dataset for `npm run dev:mock`.
 * It mirrors the JPA model (stock per site and batch, order and shipment
 * lines, movements) so that every screen can be tried without the backend.
 * Dates are relative to today so near-expiry and delays stay meaningful.
 */
import type {
  AlertStatus,
  AlertType,
  BatchStatus,
  ClientType,
  MovementType,
  OrderStatus,
  OrderType,
  QualityDecision,
  RecallStatus,
  Role,
  ShipmentStatus,
  TransportType,
  UserStatus,
} from '../types'

const DAY = 24 * 60 * 60 * 1000

export function isoDate(offsetDays: number): string {
  return new Date(Date.now() + offsetDays * DAY).toISOString().slice(0, 10)
}

export function isoDateTime(offsetDays: number, hour = 9): string {
  const date = new Date(Date.now() + offsetDays * DAY)
  date.setHours(hour, 0, 0, 0)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:00:00`
}

export interface MRegion { id: number; name: string }
export interface MSite {
  id: number; name: string; address: string | null; postCode: string | null; country: string | null
  active: boolean; regionId: number | null; lastSyncAt: string | null
  dc?: { capacity: number | null; coldStorage: boolean }
  client?: { clientType: ClientType }
}
export interface MProduct { id: number; name: string; offCode: string | null; temperatureSensitive: boolean }
export interface MBatch { id: number; name: string; offCode: string | null; expiryDate: string; status: BatchStatus; productId: number }
export interface MSupplier { id: number; name: string; codeOff: string | null; country: string | null }
export interface MTransportMode { id: number; type: TransportType; coldChain: boolean }
export interface MStock { id: number; siteId: number; batchId: number; quantity: number; reservedQuantity: number; threshold: number | null; lastUpdate: string | null }
export interface MMovement { id: number; stockId: number; userId: number; type: MovementType; quantity: number; reason: string | null; date: string; shipmentId: number | null }
export interface MUser {
  id: number; firstName: string; lastName: string; email: string; phone: string | null; role: Role; status: UserStatus
  siteId: number | null; regionId: number | null; supplierId: number | null; createdAt: string; lastLogin: string | null
}
export interface MOrderLine { id: number; productId: number; quantity: number; unitPrice: number | null }
export interface MOrder {
  id: number; number: string; date: string; wantedDate: string | null; type: OrderType; status: OrderStatus
  destinationSiteId: number; supplierIds: number[]; lines: MOrderLine[]
}
export interface MShipmentLine { id: number; batchId: number; quantity: number }
export interface MShipment {
  id: number; number: string; date: string | null; estimatedArrival: string | null; status: ShipmentStatus; cost: number | null
  orderId: number; originSiteId: number | null; destinationSiteId: number; transportModeId: number; lines: MShipmentLine[]
}
export interface MRecall { id: number; date: string; reason: string; status: RecallStatus; batchId: number; triggeredById: number }
export interface MAlert {
  id: number; type: AlertType; date: string; message: string; status: AlertStatus
  stockId: number | null; shipmentId: number | null; recallId: number | null; siteId: number | null; batchId: number | null
  recipientIds: number[]
}
export interface MAudit { id: number; date: string; action: string; details: string | null; authorId: number; targetId: number | null }
export interface MQualityDecision { batchId: number; decision: QualityDecision; comment: string; date: string }

/** Fictional password shared by every demo account (same as the S4 test accounts). */
export const DEMO_PASSWORD = 'SccDemo-Only42!'

export function createDb() {
  const regions: MRegion[] = [
    { id: 1, name: 'North' },
    { id: 2, name: 'South' },
  ]

  const sites: MSite[] = [
    { id: 1, name: 'DC Lille Lesquin', address: '3 rue de l’Aéroport, Lesquin', postCode: '59810', country: 'France', active: true, regionId: 1, lastSyncAt: isoDateTime(0, 6), dc: { capacity: 50000, coldStorage: true } },
    { id: 2, name: 'DC Marseille Port', address: '8 quai d’Arenc, Marseille', postCode: '13002', country: 'France', active: true, regionId: 2, lastSyncAt: isoDateTime(0, 6), dc: { capacity: 38000, coldStorage: true } },
    { id: 3, name: 'DC Toulouse Blagnac', address: '9 chemin de la Crabe, Blagnac', postCode: '31700', country: 'France', active: true, regionId: 2, lastSyncAt: isoDateTime(-3, 22), dc: { capacity: 33000, coldStorage: false } },
    { id: 10, name: 'North Pharmacy', address: '2 place de la Gare, Lille', postCode: '59000', country: 'France', active: true, regionId: 1, lastSyncAt: isoDateTime(0, 7), client: { clientType: 'PHARMACY' } },
    { id: 11, name: 'Lille University Hospital', address: '2 avenue Oscar Lambret, Lille', postCode: '59037', country: 'France', active: true, regionId: 1, lastSyncAt: isoDateTime(0, 7), client: { clientType: 'HOSPITAL' } },
    { id: 12, name: 'South Pharmacy', address: '5 place de la Comédie, Montpellier', postCode: '34000', country: 'France', active: true, regionId: 2, lastSyncAt: isoDateTime(-2, 18), client: { clientType: 'PHARMACY' } },
    { id: 13, name: 'Marseille Clinic', address: '20 boulevard Rabatau, Marseille', postCode: '13008', country: 'France', active: true, regionId: 2, lastSyncAt: isoDateTime(0, 7), client: { clientType: 'CLINIC' } },
    { id: 14, name: 'Old Harbour Pharmacy', address: '1 quai du Port, Marseille', postCode: '13002', country: 'France', active: false, regionId: 2, lastSyncAt: null, client: { clientType: 'PHARMACY' } },
  ]

  const products: MProduct[] = [
    { id: 1, name: 'Paracetamol 500 mg - 16 tablets', offCode: 'OFF-PRD-0001', temperatureSensitive: false },
    { id: 2, name: 'Insulin glargine 100 IU/ml - pen', offCode: 'OFF-PRD-0004', temperatureSensitive: true },
    { id: 3, name: 'Seasonal flu vaccine - syringe', offCode: 'OFF-PRD-0005', temperatureSensitive: true },
    { id: 4, name: 'Amoxicillin 1 g - 12 tablets', offCode: 'OFF-PRD-0003', temperatureSensitive: false },
    { id: 5, name: 'Salbutamol 100 µg - inhaler', offCode: 'OFF-PRD-0008', temperatureSensitive: false },
  ]

  const batches: MBatch[] = [
    { id: 1, name: 'LOT-PARA-26A', offCode: 'OFF-BAT-0001', expiryDate: isoDate(540), status: 'AVAILABLE', productId: 1 },
    { id: 2, name: 'LOT-PARA-25Z', offCode: 'OFF-BAT-0002', expiryDate: isoDate(18), status: 'AVAILABLE', productId: 1 },
    { id: 3, name: 'LOT-INSU-26C', offCode: 'OFF-BAT-0003', expiryDate: isoDate(210), status: 'AVAILABLE', productId: 2 },
    { id: 4, name: 'LOT-VACC-26D', offCode: 'OFF-BAT-0004', expiryDate: isoDate(75), status: 'QUARANTINE', productId: 3 },
    { id: 5, name: 'LOT-AMOX-25E', offCode: 'OFF-BAT-0005', expiryDate: isoDate(-12), status: 'EXPIRED', productId: 4 },
    { id: 6, name: 'LOT-SALB-26F', offCode: 'OFF-BAT-0006', expiryDate: isoDate(320), status: 'RECALLED', productId: 5 },
    { id: 7, name: 'LOT-INSU-26G', offCode: 'OFF-BAT-0007', expiryDate: isoDate(24), status: 'AVAILABLE', productId: 2 },
    { id: 8, name: 'LOT-AMOX-26H', offCode: 'OFF-BAT-0008', expiryDate: isoDate(400), status: 'AVAILABLE', productId: 4 },
  ]

  const suppliers: MSupplier[] = [
    { id: 1, name: 'North Supply', codeOff: 'OFF-SUP-0001', country: 'France' },
    { id: 2, name: 'South Supply', codeOff: 'OFF-SUP-0002', country: 'France' },
    { id: 3, name: 'Alpina Generics', codeOff: 'OFF-SUP-0003', country: 'Switzerland' },
  ]

  const transportModes: MTransportMode[] = [
    { id: 1, type: 'ROAD', coldChain: true },
    { id: 2, type: 'AIR', coldChain: true },
    { id: 3, type: 'ROAD', coldChain: false },
    { id: 4, type: 'RAIL', coldChain: false },
  ]

  const users: MUser[] = [
    { id: 1, firstName: 'Claire', lastName: 'Martin', email: 'admin@scc.example', phone: '+33 1 40 00 00 01', role: 'ADMIN', status: 'ACTIVE', siteId: null, regionId: null, supplierId: null, createdAt: isoDateTime(-300), lastLogin: isoDateTime(-1, 8) },
    { id: 2, firstName: 'Emma', lastName: 'Dubois', email: 'planner.north@scc.example', phone: '+33 3 20 00 00 02', role: 'REGIONAL_PLANNER', status: 'ACTIVE', siteId: null, regionId: 1, supplierId: null, createdAt: isoDateTime(-280), lastLogin: isoDateTime(-1, 9) },
    { id: 3, firstName: 'Hugo', lastName: 'Thomas', email: 'planner.south@scc.example', phone: '+33 4 91 00 00 03', role: 'REGIONAL_PLANNER', status: 'ACTIVE', siteId: null, regionId: 2, supplierId: null, createdAt: isoDateTime(-270), lastLogin: isoDateTime(-2, 14) },
    { id: 4, firstName: 'Nathan', lastName: 'Richard', email: 'pharmacy.north@scc.example', phone: '+33 3 20 00 00 04', role: 'PHARMACIST', status: 'ACTIVE', siteId: 10, regionId: null, supplierId: null, createdAt: isoDateTime(-250), lastLogin: isoDateTime(0, 8) },
    { id: 5, firstName: 'Chloé', lastName: 'Petit', email: 'pharmacy.south@scc.example', phone: '+33 4 67 00 00 05', role: 'PHARMACIST', status: 'ACTIVE', siteId: 12, regionId: null, supplierId: null, createdAt: isoDateTime(-240), lastLogin: isoDateTime(-3, 11) },
    { id: 6, firstName: 'Arthur', lastName: 'Laurent', email: 'quality@scc.example', phone: '+33 1 48 00 00 06', role: 'QUALITY', status: 'ACTIVE', siteId: null, regionId: null, supplierId: null, createdAt: isoDateTime(-230), lastLogin: isoDateTime(-1, 16) },
    { id: 7, firstName: 'Sofia', lastName: 'Garcia', email: 'supplier.north@scc.example', phone: '+33 3 20 11 22 07', role: 'SUPPLIER', status: 'ACTIVE', siteId: null, regionId: null, supplierId: 1, createdAt: isoDateTime(-200), lastLogin: isoDateTime(-5, 15) },
    { id: 8, firstName: 'Zoé', lastName: 'Fournier', email: 'carrier.south@scc.example', phone: '+33 2 40 00 00 08', role: 'PARTNER', status: 'ACTIVE', siteId: null, regionId: null, supplierId: 2, createdAt: isoDateTime(-190), lastLogin: isoDateTime(-4, 10) },
    { id: 9, firstName: 'Louis', lastName: 'Durand', email: 'inactive@scc.example', phone: null, role: 'PHARMACIST', status: 'INACTIVE', siteId: 10, regionId: null, supplierId: null, createdAt: isoDateTime(-180), lastLogin: isoDateTime(-120, 10) },
    { id: 10, firstName: 'Manon', lastName: 'Leroy', email: 'pending@scc.example', phone: null, role: 'PHARMACIST', status: 'PENDING', siteId: 13, regionId: null, supplierId: null, createdAt: isoDateTime(-2, 15), lastLogin: null },
  ]

  const stocks: MStock[] = [
    { id: 1, siteId: 1, batchId: 1, quantity: 5000, reservedQuantity: 0, threshold: 1000, lastUpdate: isoDateTime(0, 6) },
    { id: 2, siteId: 1, batchId: 2, quantity: 800, reservedQuantity: 0, threshold: 1000, lastUpdate: isoDateTime(0, 6) },
    { id: 3, siteId: 1, batchId: 3, quantity: 400, reservedQuantity: 0, threshold: 300, lastUpdate: isoDateTime(0, 6) },
    { id: 4, siteId: 2, batchId: 4, quantity: 600, reservedQuantity: 0, threshold: 200, lastUpdate: isoDateTime(0, 6) },
    { id: 5, siteId: 2, batchId: 6, quantity: 260, reservedQuantity: 0, threshold: 100, lastUpdate: isoDateTime(0, 6) },
    { id: 6, siteId: 2, batchId: 7, quantity: 140, reservedQuantity: 0, threshold: 100, lastUpdate: isoDateTime(0, 6) },
    { id: 7, siteId: 3, batchId: 8, quantity: 2000, reservedQuantity: 0, threshold: 500, lastUpdate: isoDateTime(-3, 22) },
    { id: 8, siteId: 10, batchId: 1, quantity: 120, reservedQuantity: 0, threshold: 50, lastUpdate: isoDateTime(0, 7) },
    { id: 9, siteId: 10, batchId: 2, quantity: 30, reservedQuantity: 0, threshold: 40, lastUpdate: isoDateTime(0, 7) },
    { id: 10, siteId: 10, batchId: 5, quantity: 15, reservedQuantity: 0, threshold: 10, lastUpdate: isoDateTime(-1, 7) },
    { id: 11, siteId: 10, batchId: 6, quantity: 0, reservedQuantity: 0, threshold: 10, lastUpdate: isoDateTime(-6, 7) },
    { id: 12, siteId: 11, batchId: 3, quantity: 60, reservedQuantity: 0, threshold: 20, lastUpdate: isoDateTime(0, 7) },
    { id: 13, siteId: 11, batchId: 6, quantity: 40, reservedQuantity: 0, threshold: 20, lastUpdate: isoDateTime(0, 7) },
    { id: 14, siteId: 12, batchId: 7, quantity: 20, reservedQuantity: 0, threshold: 30, lastUpdate: isoDateTime(-2, 18) },
    { id: 15, siteId: 13, batchId: 6, quantity: 12, reservedQuantity: 0, threshold: 10, lastUpdate: isoDateTime(0, 7) },
  ]

  const orders: MOrder[] = [
    { id: 1, number: 'ORD-2026-0001', date: isoDate(-2), wantedDate: isoDate(5), type: 'RESTOCK', status: 'CONFIRMED', destinationSiteId: 10, supplierIds: [1], lines: [{ id: 1, productId: 1, quantity: 200, unitPrice: 1.2 }, { id: 2, productId: 2, quantity: 20, unitPrice: 18.5 }] },
    { id: 2, number: 'ORD-2026-0002', date: isoDate(-4), wantedDate: isoDate(1), type: 'RESTOCK', status: 'IN_PROGRESS', destinationSiteId: 12, supplierIds: [2], lines: [{ id: 3, productId: 2, quantity: 40, unitPrice: 18.5 }] },
    { id: 3, number: 'ORD-2026-0003', date: isoDate(-20), wantedDate: isoDate(-12), type: 'PURCHASE', status: 'DELIVERED', destinationSiteId: 1, supplierIds: [1, 3], lines: [{ id: 4, productId: 1, quantity: 1000, unitPrice: 0.9 }] },
    { id: 4, number: 'ORD-2026-0004', date: isoDate(-6), wantedDate: isoDate(-1), type: 'RESTOCK', status: 'SHIPPED', destinationSiteId: 11, supplierIds: [2], lines: [{ id: 5, productId: 5, quantity: 40, unitPrice: 4.3 }] },
    { id: 5, number: 'ORD-2026-0005', date: isoDate(-1), wantedDate: isoDate(10), type: 'RESTOCK', status: 'CREATED', destinationSiteId: 13, supplierIds: [2], lines: [{ id: 6, productId: 4, quantity: 50, unitPrice: 2.1 }] },
    { id: 6, number: 'ORD-2026-0006', date: isoDate(-9), wantedDate: isoDate(-3), type: 'TRANSFER', status: 'CANCELLED', destinationSiteId: 12, supplierIds: [], lines: [{ id: 7, productId: 4, quantity: 30, unitPrice: null }] },
    { id: 7, number: 'ORD-2026-0007', date: isoDate(-15), wantedDate: isoDate(-10), type: 'RESTOCK', status: 'DELIVERED', destinationSiteId: 10, supplierIds: [2], lines: [{ id: 8, productId: 5, quantity: 30, unitPrice: 4.3 }] },
    { id: 8, number: 'ORD-2026-0008', date: isoDate(-14), wantedDate: isoDate(-9), type: 'RESTOCK', status: 'DELIVERED', destinationSiteId: 13, supplierIds: [2], lines: [{ id: 9, productId: 5, quantity: 12, unitPrice: 4.3 }] },
  ]

  const shipments: MShipment[] = [
    { id: 1, number: 'SHP-2026-0001', date: isoDate(-1), estimatedArrival: isoDateTime(1, 14), status: 'IN_TRANSIT', cost: 420, orderId: 2, originSiteId: 2, destinationSiteId: 12, transportModeId: 1, lines: [{ id: 1, batchId: 7, quantity: 40 }] },
    { id: 2, number: 'SHP-2026-0002', date: isoDate(-14), estimatedArrival: isoDateTime(-12, 10), status: 'DELIVERED', cost: 1250, orderId: 3, originSiteId: null, destinationSiteId: 1, transportModeId: 3, lines: [{ id: 2, batchId: 1, quantity: 1000 }] },
    { id: 3, number: 'SHP-2026-0003', date: isoDate(-4), estimatedArrival: isoDateTime(-1, 16), status: 'DELAYED', cost: 310, orderId: 4, originSiteId: 2, destinationSiteId: 11, transportModeId: 3, lines: [{ id: 3, batchId: 6, quantity: 40 }] },
    { id: 4, number: 'SHP-2026-0004', date: isoDate(-12), estimatedArrival: isoDateTime(-10, 11), status: 'DELIVERED', cost: 290, orderId: 7, originSiteId: 2, destinationSiteId: 10, transportModeId: 3, lines: [{ id: 4, batchId: 6, quantity: 30 }] },
    { id: 5, number: 'SHP-2026-0005', date: isoDate(-11), estimatedArrival: isoDateTime(-9, 11), status: 'DELIVERED', cost: 260, orderId: 8, originSiteId: 2, destinationSiteId: 13, transportModeId: 3, lines: [{ id: 5, batchId: 6, quantity: 12 }] },
  ]

  // Initial IN for every line, then the shipment and dispensing history.
  let movementId = 0
  const movements: MMovement[] = []
  const move = (stockId: number, type: MovementType, quantity: number, reason: string, offsetDays: number, userId = 1, shipmentId: number | null = null) =>
    movements.push({ id: ++movementId, stockId, userId, type, quantity, reason, date: isoDateTime(offsetDays, 10), shipmentId })

  move(1, 'IN', 4000, 'Initial stock', -60)
  move(1, 'IN', 1000, 'Purchase order ORD-2026-0003', -12, 1, 2)
  move(2, 'IN', 800, 'Initial stock', -60)
  move(3, 'IN', 400, 'Initial stock', -60)
  move(4, 'IN', 600, 'Initial stock', -60)
  move(5, 'IN', 342, 'Initial stock', -60)
  move(5, 'OUT', 30, 'Shipment SHP-2026-0004', -12, 3, 4)
  move(5, 'OUT', 12, 'Shipment SHP-2026-0005', -11, 3, 5)
  move(5, 'OUT', 40, 'Shipment SHP-2026-0003', -4, 3, 3)
  move(6, 'IN', 180, 'Initial stock', -60)
  move(6, 'OUT', 40, 'Shipment SHP-2026-0001', -1, 3, 1)
  move(7, 'IN', 2000, 'Initial stock', -60)
  move(8, 'IN', 150, 'Initial stock', -45)
  move(8, 'OUT', 30, 'Dispensed', -2, 4)
  move(9, 'IN', 40, 'Initial stock', -45)
  move(9, 'OUT', 8, 'Dispensed', -3, 4)
  move(9, 'ADJUSTMENT', -2, 'Damaged packaging', -1, 4)
  move(10, 'IN', 20, 'Initial stock', -90)
  move(10, 'ADJUSTMENT', -5, 'Destruction of expired units', -5, 4)
  move(11, 'IN', 30, 'Shipment SHP-2026-0004', -10, 4, 4)
  move(11, 'OUT', 30, 'Dispensed', -7, 4)
  move(12, 'IN', 60, 'Initial stock', -40)
  move(13, 'IN', 40, 'Initial stock', -30)
  move(14, 'IN', 20, 'Initial stock', -20)
  move(15, 'IN', 12, 'Shipment SHP-2026-0005', -9, 1, 5)

  const recalls: MRecall[] = [
    { id: 1, date: isoDateTime(-2, 11), reason: 'Particle contamination reported by the supplier on the inhaler valves.', status: 'ACTIVE', batchId: 6, triggeredById: 6 },
  ]

  const alerts: MAlert[] = [
    { id: 1, type: 'STOCK', date: isoDateTime(0, 6), message: 'LOT-PARA-25Z at DC Lille Lesquin is below its threshold (800 < 1000).', status: 'OPEN', stockId: 2, shipmentId: null, recallId: null, siteId: 1, batchId: 2, recipientIds: [1, 2] },
    { id: 2, type: 'STOCK', date: isoDateTime(0, 7), message: 'LOT-PARA-25Z at North Pharmacy is below its threshold (30 < 40).', status: 'OPEN', stockId: 9, shipmentId: null, recallId: null, siteId: 10, batchId: 2, recipientIds: [1, 2, 4] },
    { id: 3, type: 'EXPIRY', date: isoDateTime(0, 7), message: 'LOT-PARA-25Z expires in 18 days at North Pharmacy.', status: 'ACKNOWLEDGED', stockId: 9, shipmentId: null, recallId: null, siteId: 10, batchId: 2, recipientIds: [1, 2, 4] },
    { id: 4, type: 'EXPIRY', date: isoDateTime(-1, 7), message: 'LOT-INSU-26G expires in 24 days at South Pharmacy.', status: 'OPEN', stockId: 14, shipmentId: null, recallId: null, siteId: 12, batchId: 7, recipientIds: [1, 3, 5] },
    { id: 5, type: 'DELAY', date: isoDateTime(0, 8), message: 'Shipment SHP-2026-0003 to Lille University Hospital is late (expected yesterday).', status: 'OPEN', stockId: null, shipmentId: 3, recallId: null, siteId: 11, batchId: null, recipientIds: [1, 2, 3] },
    { id: 6, type: 'RECALL', date: isoDateTime(-2, 11), message: 'Recall of LOT-SALB-26F: quarantine all units and return them to the distribution center.', status: 'OPEN', stockId: 13, shipmentId: null, recallId: 1, siteId: 11, batchId: 6, recipientIds: [1, 6] },
    { id: 7, type: 'RECALL', date: isoDateTime(-2, 11), message: 'Recall of LOT-SALB-26F: quarantine all units and return them to the distribution center.', status: 'RESOLVED', stockId: 11, shipmentId: null, recallId: 1, siteId: 10, batchId: 6, recipientIds: [1, 4, 6] },
    { id: 8, type: 'RECALL', date: isoDateTime(-2, 11), message: 'Recall of LOT-SALB-26F: quarantine all units and return them to the distribution center.', status: 'OPEN', stockId: 15, shipmentId: null, recallId: 1, siteId: 13, batchId: 6, recipientIds: [1, 6] },
    { id: 9, type: 'QUALITY', date: isoDateTime(-3, 15), message: 'LOT-VACC-26D placed in quarantine after a temperature excursion during storage.', status: 'ACKNOWLEDGED', stockId: 4, shipmentId: null, recallId: null, siteId: 2, batchId: 4, recipientIds: [1, 3, 6] },
  ]

  const audit: MAudit[] = [
    { id: 1, date: isoDateTime(-2, 15), action: 'USER_CREATED', details: 'Pharmacist account created for Marseille Clinic', authorId: 1, targetId: 10 },
    { id: 2, date: isoDateTime(-3, 15), action: 'BATCH_QUARANTINED', details: 'LOT-VACC-26D: temperature excursion (TEMPERATURE, HIGH)', authorId: 6, targetId: null },
    { id: 3, date: isoDateTime(-2, 11), action: 'RECALL_TRIGGERED', details: 'Recall #1 on LOT-SALB-26F, 4 sites notified', authorId: 6, targetId: null },
    { id: 4, date: isoDateTime(-1, 10), action: 'STOCK_ADJUSTED', details: 'Stock #9 LOT-PARA-25Z: -2 (Damaged packaging)', authorId: 4, targetId: null },
    { id: 5, date: isoDateTime(-120, 10), action: 'USER_DEACTIVATED', details: 'Account deactivated after leaving the company', authorId: 1, targetId: 9 },
  ]

  const qualityDecisions: MQualityDecision[] = [
    { batchId: 4, decision: 'QUARANTINE', comment: 'Temperature excursion of 4 hours at 12 °C in cold room B.', date: isoDateTime(-3, 15) },
  ]

  return { regions, sites, products, batches, suppliers, transportModes, users, stocks, movements, orders, shipments, recalls, alerts, audit, qualityDecisions }
}

export type MockDb = ReturnType<typeof createDb>
