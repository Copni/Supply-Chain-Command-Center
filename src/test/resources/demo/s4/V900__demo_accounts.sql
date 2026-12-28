INSERT INTO regions (id, name) VALUES (401, 'Demo North'), (402, 'Demo South');

INSERT INTO site (id_site, name, active, region_id) VALUES
    (401, 'Demo North Pharmacy', TRUE, 401),
    (402, 'Demo South Pharmacy', TRUE, 402);
INSERT INTO client (id_site, client_type) VALUES (401, 'PHARMACY'), (402, 'PHARMACY');

INSERT INTO supplier (id_supplier, name) VALUES (401, 'Demo North Supply'), (402, 'Demo South Supply');

-- These accounts are only loaded explicitly on the test classpath.
-- All use the fictional password SccDemo-Only42!.
INSERT INTO users (last_name, first_name, email, password, role, status, creation_date, id_site, region_id, id_supplier)
SELECT 'Demo', account.first_name, account.email, '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.',
       account.role, account.status, CURRENT_TIMESTAMP, account.site_id, account.region_id, account.supplier_id
FROM (VALUES
    ('Administrator', 'admin@scc.example', 'ADMIN', 'ACTIVE', NULL, NULL, NULL),
    ('North Planner', 'planner.north@scc.example', 'REGIONAL_PLANNER', 'ACTIVE', NULL, 401, NULL),
    ('North Pharmacist', 'pharmacy.north@scc.example', 'PHARMACIST', 'ACTIVE', 401, NULL, NULL),
    ('South Pharmacist', 'pharmacy.south@scc.example', 'PHARMACIST', 'ACTIVE', 402, NULL, NULL),
    ('Quality Officer', 'quality@scc.example', 'QUALITY', 'ACTIVE', NULL, NULL, NULL),
    ('North Supplier', 'supplier.north@scc.example', 'SUPPLIER', 'ACTIVE', NULL, NULL, 401),
    ('South Carrier', 'carrier.south@scc.example', 'PARTNER', 'ACTIVE', NULL, NULL, 402),
    ('Inactive Pharmacist', 'inactive@scc.example', 'PHARMACIST', 'INACTIVE', 401, NULL, NULL),
    ('Pending Pharmacist', 'pending@scc.example', 'PHARMACIST', 'PENDING', 401, NULL, NULL),
    ('Unassigned Planner', 'unassigned@scc.example', 'REGIONAL_PLANNER', 'ACTIVE', NULL, NULL, NULL)
) AS account(first_name, email, role, status, site_id, region_id, supplier_id);
