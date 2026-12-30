# REST API contract — Vue front-end ↔ Spring Boot

The Vue front-end (`frontend/`) is finished and calls the endpoints below. Each
JSON body is typed in `frontend/src/api/types.ts` (field names, enums and
nullability there are the reference). The mock API in
`frontend/src/api/mock/handlers.ts` implements every endpoint with the same
business rules: read it as an executable specification when writing the Java.

Run the front without the backend: `cd frontend && npm run dev:mock`.

## 1. General rules

| Topic | Rule |
|---|---|
| Prefix | `/api/v1/...` (except the existing `GET /api/me`) |
| Format | JSON, camelCase. Dates ISO-8601: `LocalDate` → `"2027-01-20"`, `LocalDateTime` → `"2027-01-20T14:30:00"` (no time zone). Money: JSON number. Enums: exact Java names. |
| Auth | Spring Security session (form login, already done). `POST /login` with `email`, `password`, `_csrf`. Success redirects to `/api/me`. `POST /logout`. |
| CSRF | Stays enabled. The front sends the token in the `X-CSRF-TOKEN` header (read from the `_csrf` field of the generated `/login` page), or in `X-XSRF-TOKEN` if you switch to `CookieCsrfTokenRepository.withHttpOnlyFalse()` (simpler, recommended). |
| 401 vs redirect | The front sends `X-Requested-With: XMLHttpRequest`. A 401 or a redirect to `/login` are both understood as "session expired". |
| Scope | The backend filters every list by the user's scope (`AccountAccess`). The front hides buttons by role but never relies on that for security. |
| Not found / forbidden | 404 when the id does not exist, 403 when it exists but is outside the scope or the role is not allowed. |

### Error body (one `@RestControllerAdvice`)

```json
{
  "timestamp": "2027-01-10T09:12:00",
  "status": 422,
  "error": "Unprocessable Entity",
  "code": "COLD_CHAIN_REQUIRED",
  "message": "This order contains temperature-sensitive products: choose a refrigerated transport mode.",
  "path": "/api/v1/shipments",
  "fieldErrors": [{ "field": "transportModeId", "message": "Choose a refrigerated mode." }]
}
```

`message` is displayed as-is to the user: no stack trace, no SQL. `fieldErrors`
is shown under the matching form field (`lines[0].quantity` style for lists).

| Status | When | `code` examples |
|---|---|---|
| 400 | Bean Validation / malformed input | `VALIDATION_FAILED` |
| 401 | No session | `UNAUTHENTICATED` |
| 403 | Role or scope | `FORBIDDEN`, `SITE_FORBIDDEN` |
| 404 | Unknown id | `NOT_FOUND` |
| 409 | Duplicate / state conflict | `EMAIL_TAKEN`, `DUPLICATE_BATCH`, `STOCK_LINE_EXISTS`, `RECALL_ALREADY_ACTIVE`, `BATCH_RECALLED` |
| 422 | Business rule broken | `COLD_CHAIN_REQUIRED`, `BATCH_BLOCKED`, `INSUFFICIENT_STOCK`, `NO_STOCK`, `INVALID_TRANSITION`, `ORDER_NOT_PLANNABLE`, `ORDER_HAS_SHIPMENT`, `NOT_IN_QUARANTINE`, `LAST_ADMIN`, `SELF_DEACTIVATION` |

## 2. Endpoints by use case

Roles: ADM = ADMIN, RP = REGIONAL_PLANNER, PH = PHARMACIST, QA = QUALITY,
SUP = SUPPLIER, PAR = PARTNER. "all" = any signed-in user (filtered by scope).

### Session (done)
| Method | Path | Roles | Response |
|---|---|---|---|
| GET | `/api/me` | all | `Me` |

### UC14 View Site Stock — Dev B
| Method | Path | Roles | Body / query | Response |
|---|---|---|---|---|
| GET | `/sites/{siteId}/stock` | ADM, RP (region), PH (own site), QA | `?productId&status&coldChain` | `SiteStock` |
| GET | `/stocks/{stockId}` | same scope | | `StockLine` |

Rules computed by the backend:
- **BR1** `available = max(0, quantity − reservedQuantity)`, and `0` when the batch is blocked (status ≠ AVAILABLE or expiry date passed).
- **BR2** `lines` sorted by `expiryDate` ascending (FEFO).
- **BR3** `status`, first match wins: `QUARANTINED` (batch QUARANTINE or RECALLED) → `EXPIRED` (batch EXPIRED or date passed) → `EXPIRING_SOON` (≤ 30 days) → `LOW_STOCK` (`threshold` set and `available < threshold`) → `IN_STOCK`.
- `summary` is computed on **all** lines of the site (not the filtered ones): `batchCount`, `availableUnits`, `expiringSoon`, `expired`, `lowStock`.
- **A4** `stale = lastSyncAt == null || lastSyncAt older than 24 h`.
- `incomingDeliveries` = shipments to this site with status PLANNED, IN_TRANSIT or DELAYED.
- A2 (pharmacist without site) is handled by the front from `Me.siteId == null`; the backend answers 403 for any other site.

### UC03 Manage Stock — Dev B
| Method | Path | Roles | Body | Response |
|---|---|---|---|---|
| GET | `/stocks/{stockId}/movements` | stock scope | | `StockMovement[]` (most recent first) |
| POST | `/stocks/{stockId}/movements` | ADM, PH (own site) | `MovementInput` | `StockMovement` (201) |
| POST | `/sites/{siteId}/stock` | ADM, PH (own site) | `NewStockLineInput` | `StockLine` (201) |

- `IN`/`OUT`: `quantity` > 0. `ADJUSTMENT`: `quantity` ≠ 0 (negative removes units) and `reason` required.
- `OUT` on a blocked batch → 422 `BATCH_BLOCKED`.
- `quantity + delta < reservedQuantity` → 422 `INSUFFICIENT_STOCK`.
- Update `Stock.quantity` and `Stock.lastUpdate` in the same transaction as the movement (sum of movements = quantity).
- New line: 409 `STOCK_LINE_EXISTS` if the site already has the batch; also creates the initial `IN` movement.

### Manual orders "CMD" — Dev B (list/detail are UC06, Dev A)
| Method | Path | Roles | Body | Response |
|---|---|---|---|---|
| GET | `/orders` | all (scope) | `?status&siteId` | `OrderSummary[]` |
| GET | `/orders/{id}` | all (scope) | | `OrderDetail` |
| POST | `/orders` | ADM, RP (sites of region) | `OrderInput` | `OrderDetail` (201) |
| PATCH | `/orders/{id}/status` | ADM, RP | `{ "status": "CONFIRMED" }` | `OrderDetail` |

- Number format `ORD-<year>-<0000>`, status `CREATED`, at least one line, quantities > 0, `wantedDate` not in the past.
- Transitions: CREATED → CONFIRMED | CANCELLED; CONFIRMED → CANCELLED; IN_PROGRESS → CANCELLED. Others → 422 `INVALID_TRANSITION`. Cancelling with a non-cancelled shipment → 422 `ORDER_HAS_SHIPMENT`.
- Scope: RP = destination in region, PH = destination is own site, SUP/PAR = orders linked to their supplier.

### F6 legacy report — Dev B
| Method | Path | Roles | Query | Response |
|---|---|---|---|---|
| GET | `/reports/expired-batches` | ADM, QA | `?from&to` (LocalDate, inclusive) | `ExpiredBatchReportRow[]` |

One row per negative `ADJUSTMENT` movement dated on or after the batch expiry date, filtered on the movement date, most recent first; `quantity` is positive (units destroyed). CSV export is done by the front.

### UC08 Dashboard — Dev A
| GET | `/dashboard` | ADM (network), RP (region) | | `Dashboard` |
|---|---|---|---|---|

Indicators: low-stock lines (BR3 LOW_STOCK logic, excluding blocked), distinct batches expiring within 30 days, shipments PLANNED/IN_TRANSIT/DELAYED, OPEN alerts of the user (all for ADM). Lists `lowStock` and `expiringSoon` (FEFO).

### UC02 Manage Users — Dev A (ADMIN only)
| Method | Path | Body | Response |
|---|---|---|---|
| GET | `/users?role&status&q` | | `User[]` |
| POST | `/users` | `UserCreateInput` (password ≥ 12, BCrypt) | `User` (201), 409 `EMAIL_TAKEN` |
| PUT | `/users/{id}` | `UserInput` + `version` | `User` |
| POST | `/users/{id}/deactivate` | `{ version, reason }` | `User` (422 `LAST_ADMIN`, `SELF_DEACTIVATION`) |
| POST | `/users/{id}/reactivate` | `{ version }` | `User` |
| POST | `/users/{id}/reset-password` | `{ newPassword, version? }` | 204 |

Use the returned `version` for subsequent edits. A stale edit returns 409 `STALE_USER`. Deactivation requires a reason (1–450 characters).

Attachment per role: PH → `siteId`, RP → `regionId`, SUP/PAR → `supplierId`, required.

### UC04 Manage Data — Dev A (reads: all; writes: ADMIN)
`GET/POST /sites`, `GET/PUT /sites/{id}` (`?kind&active`), `GET /regions`,
`GET/POST /products`, `PUT /products/{id}`, `GET/POST /batches` (`?productId&status&number`),
`PUT /batches/{id}` (409 `DUPLICATE_BATCH`), `GET/POST /suppliers`, `PUT /suppliers/{id}`,
`GET/POST /transport-modes`, `PUT /transport-modes/{id}`. Types: `Site`/`SiteInput`,
`Product`/`ProductInput`, `Batch`/`BatchInput` (`batchNumber` = `Batch.name`),
`Supplier`/`SupplierInput`, `TransportMode`/`TransportModeInput`.

### UC07 Manage Shipment / UC09 Incoming Deliveries — Dev C
| Method | Path | Roles | Body | Response |
|---|---|---|---|---|
| GET | `/shipments` | ADM, RP, SUP, PAR (scope) | `?status&siteId&orderId` | `ShipmentSummary[]` |
| GET | `/shipments/{id}` | scope (+ PH if destination) | | `ShipmentDetail` |
| GET | `/orders/{id}/shipment-proposal` | ADM, RP | | `ShipmentProposal` (nothing saved) |
| POST | `/shipments` | ADM, RP | `ShipmentInput` | `ShipmentDetail` (201) |
| PATCH | `/shipments/{id}/status` | ADM, RP | `{ "status": "IN_TRANSIT" }` | `ShipmentDetail` |
| GET | `/sites/{id}/incoming-deliveries` | ADM, RP, PH (own site) | | `ShipmentSummary[]` (by ETA) |

Proposal: origin = active DC (with cold storage if any product is temperature-sensitive) that covers the order best, FEFO allocation of non-blocked batches; options = every transport mode with `estimatedCost`, `estimatedDelayHours`, `coldChainOK`, `explanation`; recommended = among cold-chain-compliant modes, those arriving before `wantedDate`, cheapest first. POST with a non-refrigerated mode for a cold order → 422 `COLD_CHAIN_REQUIRED`. Creating reserves the allocated quantities and sets the order IN_PROGRESS.
Transitions: PLANNED → IN_TRANSIT (OUT movements at origin, order SHIPPED) | CANCELLED (release reservations, order CONFIRMED); IN_TRANSIT ↔ DELAYED (DELAY alert); IN_TRANSIT/DELAYED → DELIVERED (IN movements at destination, order DELIVERED).

### UC11 Recall / traceability, UC12 Quality, UC05 Alerts, audit — Dev D
| Method | Path | Roles | Body | Response |
|---|---|---|---|---|
| GET | `/batches/trace?number=` | ADM, QA, RP | | `BatchTrace` |
| GET | `/recalls` · `/recalls/{id}` | ADM, QA | | `Recall[]` · `RecallDetail` |
| POST | `/recalls` | QA | `RecallInput` (reason ≥ 10 chars) | `RecallDetail` (201) |
| PATCH | `/recalls/{id}/status` | QA | `{ "status": "COMPLETED" }` | `RecallDetail` |
| GET | `/quality/batches` | ADM, QA | | `QualityBatch[]` |
| POST | `/batches/{id}/quality-decisions` | QA | `QualityDecisionInput` | `QualityBatch` |
| GET | `/alerts?scope=mine|all&status&type` | all (`all`: ADM) | | `Alert[]` |
| PATCH | `/alerts/{id}/status` | recipient or ADM | `{ "status": "ACKNOWLEDGED" }` | `Alert` |
| GET | `/audit-logs?limit=` | ADM | | `AuditLog[]` |

Recall: batch → RECALLED, `RECALL` alert to every site still holding it, audit entry; 409 `RECALL_ALREADY_ACTIVE`. Quality: QUARANTINE blocks the batch, RELEASE only from QUARANTINE (422 `NOT_IN_QUARANTINE`), each decision raises a `QUALITY` alert.

## 3. Changes needed on the Java side (outside the UCs)

1. `AlertType`: add `EXPIRY` (near-expiry alerts).
2. `Alert.recall`: make it optional (`nullable = true`), an alert is not always about a recall.
3. One `@RestControllerAdvice` producing the error body above.
4. Recommended: `CookieCsrfTokenRepository.withHttpOnlyFalse()` + `CsrfTokenRequestAttributeHandler` (the front reads `XSRF-TOKEN`). The default setup also works.
5. Quality decisions (UC12) need a table (`QualityIssue`: batch, type, severity, decision, comment, author, date) — not in the current model.
6. Use DTOs (Java `record`s) matching `types.ts`, never return entities (lazy loading, cycles, password hash).
