# Supply Chain Command Center — front-end

Vue 3 + TypeScript + Vite + Vue Router + Pinia. No UI library: plain CSS in
`src/styles/main.css` (light and dark themes, responsive down to phone width).

## Commands

```bash
npm install
npm run dev:mock   # http://localhost:5173 with the in-browser mock API (no backend needed)
npm run dev        # http://localhost:5173, proxies /api, /login, /logout to Spring Boot on :8080
npm run build      # type check (vue-tsc) + production build in dist/
npm run typecheck
```

Demo accounts (fictional data, mock mode and the V900 test dataset):
`admin@scc.example`, `planner.north@scc.example`, `pharmacy.north@scc.example`,
`pharmacy.south@scc.example`, `quality@scc.example`, `supplier.north@scc.example`,
`carrier.south@scc.example` — password `SccDemo-Only42!`. They are listed on the
sign-in page in development only.

The backend URL used by the dev proxy is `VITE_BACKEND_URL` in `.env`.
The sign-in route is `/signin` (`/login` belongs to Spring Security).

## Structure

```
src/
  api/          http client (CSRF, errors), auth, endpoints, types.ts (the contract)
  api/mock/     in-memory backend used by `npm run dev:mock`
  components/   AppShell, DataTable, AsyncBlock, ModalDialog, StatusBadge…
  composables/  useAsync / useAction (loading, error, no stale data)
  config/       enum labels and colours, navigation per role
  router/       routes with allowed roles, session guard
  stores/       session, reference data cache, toasts
  views/        one folder per functional area
```

| Screen | Route | Use case |
|---|---|---|
| Dashboard | `/dashboard` | UC08 |
| Site stock, movements | `/stock`, `/stock/:id/movements` | UC14, UC03 |
| Incoming deliveries | `/deliveries` | UC09 |
| Orders, new order | `/orders`, `/orders/new`, `/orders/:id` | UC06, CMD |
| Plan shipment, shipments | `/orders/:id/plan`, `/shipments`, `/shipments/:id` | UC07 |
| Traceability, recalls | `/traceability`, `/recalls…` | UC11 |
| Quality issues | `/quality` | UC12 |
| Alerts | `/alerts` | UC05 |
| Users, reference data, audit | `/admin/…` | UC02, UC04 |
| Compliance reports | `/reports` | F6 |

The REST contract the Java code has to implement is in `../docs/API_CONTRACT.md`.
