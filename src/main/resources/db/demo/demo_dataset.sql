-- =====================================================================
-- Fictional demo dataset (S3), SQL version of the S3DemoData test fixture.
-- Target: a database already migrated by Flyway (V1 + V2).
-- NOT a Flyway migration: run it by hand, once, in a single transaction.
--
-- * Ids start at 1001 so that they never collide with existing rows;
--   the identity sequences are realigned at the end (PostgreSQL).
-- * Dates are relative to the day the script is run.
-- * Every account uses the fictional password: SccDemo-Only42!
-- * A second run fails on the unique region names and changes nothing.
-- =====================================================================

-- ---------------------------------------------------------------- regions and sites
INSERT INTO regions (id, name) VALUES (1001, 'Demo North'), (1002, 'Demo South');

INSERT INTO site (id_site, name, address, post_code, country, active, region_id, last_sync_at) VALUES
    (1001, 'Demo North Hub', NULL, NULL, 'France', TRUE, 1001, CURRENT_TIMESTAMP),
    (1002, 'Demo North Pharmacy', NULL, NULL, 'France', TRUE, 1001, CURRENT_TIMESTAMP),
    (1003, 'Demo South Hospital', NULL, NULL, 'France', TRUE, 1002, CURRENT_TIMESTAMP),
    -- Never synchronised: shows the "data may be out of date" warning (UC14 A4).
    (1004, 'Demo South Pharmacy', NULL, NULL, 'France', TRUE, 1002, NULL);

INSERT INTO distribution_center (id_site, capacity, cold_storage) VALUES (1001, 500, TRUE);
INSERT INTO client (id_site, client_type) VALUES
    (1002, 'PHARMACY'),
    (1003, 'HOSPITAL'),
    (1004, 'PHARMACY');

INSERT INTO supplier (id_supplier, name, code_off, country) VALUES
    (1001, 'Demo North Supply', 'SUP-NORTH', 'France'),
    (1002, 'Demo South Supply', 'SUP-SOUTH', 'France');

-- ---------------------------------------------------------------- accounts
INSERT INTO users (id_user, last_name, first_name, email, password, phone, role, status,
                   creation_date, last_login, id_site, id_supplier, region_id) VALUES
    (1001, 'Demo', 'Admin', 'admin@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'ADMIN', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, NULL, NULL),
    (1002, 'Demo', 'North planner', 'planner.north@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'REGIONAL_PLANNER', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, NULL, 1001),
    (1003, 'Demo', 'South planner', 'planner.south@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'REGIONAL_PLANNER', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, NULL, 1002),
    (1004, 'Demo', 'North pharmacist', 'pharmacy.north@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'PHARMACIST', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, 1002, NULL, NULL),
    (1005, 'Demo', 'Hospital pharmacist', 'hospital.south@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'PHARMACIST', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, 1003, NULL, NULL),
    (1006, 'Demo', 'South pharmacist', 'pharmacy.south@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'PHARMACIST', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, 1004, NULL, NULL),
    (1007, 'Demo', 'Quality officer', 'quality@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'QUALITY', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, NULL, NULL),
    (1008, 'Demo', 'Supplier', 'supplier.north@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'SUPPLIER', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, 1001, NULL),
    (1009, 'Demo', 'Carrier', 'carrier.south@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'PARTNER', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, NULL, 1002, NULL),
    (1010, 'Demo', 'Inactive pharmacist', 'inactive@solvana.example', '$2a$10$NHV1wq0zv2owLmahPs16UO7GcgHAHsckx7YGeYL3BrLQ98S7faUl.', NULL, 'PHARMACIST', 'INACTIVE', CURRENT_TIMESTAMP - INTERVAL '30' DAY, NULL, 1002, NULL, NULL);

-- ---------------------------------------------------------------- products and batches
INSERT INTO product (id_product, name, off_code, temperature_sensitive) VALUES
    (1001, 'Ambient pack', 'PROD-AMBIENT', FALSE),
    (1002, 'Refrigerated pack', 'PROD-COLD', TRUE),
    (1003, 'Dressing pack', 'PROD-DRESSING', FALSE);

INSERT INTO batch (id_batch, name, off_code, expiry_date, status, id_product) VALUES
    (1001, 'Network trace batch', 'LOT-TRACE', CURRENT_DATE + 90, 'AVAILABLE', 1001),
    (1002, 'Regular batch', 'LOT-REGULAR', CURRENT_DATE + 120, 'AVAILABLE', 1001),
    (1003, 'Near-expiry batch', 'LOT-SOON', CURRENT_DATE + 7, 'AVAILABLE', 1001),
    (1004, 'Low stock batch', 'LOT-LOW', CURRENT_DATE + 120, 'AVAILABLE', 1003),
    (1005, 'Expired batch', 'LOT-EXPIRED', CURRENT_DATE - 2, 'EXPIRED', 1001),
    (1006, 'Recalled batch', 'LOT-RECALLED', CURRENT_DATE + 60, 'RECALLED', 1003),
    (1007, 'Early refrigerated batch', 'LOT-COLD-EARLY', CURRENT_DATE + 3, 'AVAILABLE', 1002),
    (1008, 'Late refrigerated batch', 'LOT-COLD-LATE', CURRENT_DATE + 50, 'AVAILABLE', 1002),
    (1009, 'Quarantined refrigerated batch', 'LOT-COLD-HOLD', CURRENT_DATE + 2, 'QUARANTINE', 1002);

-- ---------------------------------------------------------------- stock (one line per site and batch)
INSERT INTO stock (id_stock, quantity, reserved_quantity, threshold, last_update, id_site, batch_id) VALUES
    (1001, 40, 0, 10, CURRENT_TIMESTAMP, 1001, 1001),
    (1002, 4, 0, 2, CURRENT_TIMESTAMP, 1002, 1001),
    (1003, 0, 0, 2, CURRENT_TIMESTAMP, 1003, 1001),
    (1004, 30, 6, 5, CURRENT_TIMESTAMP, 1001, 1007),
    (1005, 24, 5, 10, CURRENT_TIMESTAMP, 1001, 1002),
    (1006, 25, 0, 10, CURRENT_TIMESTAMP, 1002, 1002),
    (1007, 12, 0, 10, CURRENT_TIMESTAMP, 1002, 1003),
    (1008, 3, 0, 10, CURRENT_TIMESTAMP, 1002, 1004),
    (1009, 6, 0, 10, CURRENT_TIMESTAMP, 1002, 1005),
    (1010, 2, 0, 5, CURRENT_TIMESTAMP, 1003, 1006),
    (1011, 20, 0, 5, CURRENT_TIMESTAMP, 1001, 1008),
    (1012, 10, 0, 5, CURRENT_TIMESTAMP, 1001, 1009);

-- ---------------------------------------------------------------- orders and shipments
INSERT INTO transport_modes (id, type, cold_chain) VALUES
    (1001, 'ROAD', FALSE),
    (1002, 'ROAD', TRUE);

INSERT INTO orders (id, number_order, date, type, status, wanted_date, destination_site_id) VALUES
    (1001, 'ORDER-1', CURRENT_DATE, 'RESTOCK', 'CONFIRMED', CURRENT_DATE + 2, 1002),
    (1002, 'ORDER-2', CURRENT_DATE - 1, 'RESTOCK', 'IN_PROGRESS', CURRENT_DATE + 2, 1002),
    (1003, 'ORDER-3', CURRENT_DATE - 1, 'RESTOCK', 'SHIPPED', CURRENT_DATE + 1, 1002),
    (1004, 'ORDER-4', CURRENT_DATE - 12, 'RESTOCK', 'DELIVERED', CURRENT_DATE - 10, 1002),
    (1005, 'ORDER-5', CURRENT_DATE - 9, 'RESTOCK', 'DELIVERED', CURRENT_DATE - 7, 1003),
    (1006, 'ORDER-6', CURRENT_DATE, 'RESTOCK', 'IN_PROGRESS', CURRENT_DATE + 2, 1004);

INSERT INTO order_suppliers (order_id, supplier_id) VALUES
    (1001, 1001), (1002, 1001), (1003, 1001), (1004, 1001), (1005, 1002), (1006, 1002);

INSERT INTO order_lines (id, order_id, product_id, quantity, unit_price) VALUES
    (1001, 1001, 1002, 25, NULL),
    (1002, 1002, 1002, 6, NULL),
    (1003, 1003, 1001, 8, NULL),
    (1004, 1004, 1001, 10, NULL),
    (1005, 1005, 1001, 12, NULL),
    (1006, 1006, 1001, 5, NULL);

INSERT INTO shipments (id, number_ship, date, estimated_arrival, status, cost, order_id,
                       destination_site_id, transport_mode_id, origin_site_id) VALUES
    (1001, 'SHIP-1', CURRENT_DATE + 1, CURRENT_TIMESTAMP + INTERVAL '42' HOUR, 'PLANNED', NULL, 1002, 1002, 1002, 1001),
    (1002, 'SHIP-2', CURRENT_DATE, CURRENT_TIMESTAMP + INTERVAL '12' HOUR, 'IN_TRANSIT', NULL, 1003, 1002, 1001, 1001),
    (1003, 'SHIP-3', CURRENT_DATE - 11, CURRENT_TIMESTAMP - INTERVAL '10' DAY, 'DELIVERED', NULL, 1004, 1002, 1001, 1001),
    (1004, 'SHIP-4', CURRENT_DATE - 8, CURRENT_TIMESTAMP - INTERVAL '7' DAY, 'DELIVERED', NULL, 1005, 1003, 1001, 1001),
    (1005, 'SHIP-5', CURRENT_DATE + 1, CURRENT_TIMESTAMP + INTERVAL '38' HOUR, 'PLANNED', NULL, 1006, 1004, 1001, 1001);

INSERT INTO shipment_lines (id, shipment_id, batch_id, quantity) VALUES
    (1001, 1001, 1007, 6),
    (1002, 1002, 1002, 8),
    (1003, 1003, 1001, 10),
    (1004, 1004, 1001, 12),
    (1005, 1005, 1002, 5);

-- ---------------------------------------------------------------- stock movements
-- History of the "trace" batch, as in the fixture (net result = quantities above),
-- plus one initial receipt for every other line so that the history matches the stock.
INSERT INTO stock_movements (id, stock_id, user_id, type, quantity, reason, date) VALUES
    (1001, 1001, 1001, 'IN', 62, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '15' DAY),
    (1002, 1001, 1002, 'OUT', 10, 'Dispatch SHIP-3', CURRENT_TIMESTAMP - INTERVAL '11' DAY),
    (1003, 1002, 1004, 'IN', 10, 'Receive SHIP-3', CURRENT_TIMESTAMP - INTERVAL '10' DAY),
    (1004, 1001, 1003, 'OUT', 12, 'Dispatch SHIP-4', CURRENT_TIMESTAMP - INTERVAL '8' DAY),
    (1005, 1003, 1005, 'IN', 12, 'Receive SHIP-4', CURRENT_TIMESTAMP - INTERVAL '7' DAY),
    (1006, 1002, 1004, 'OUT', 6, 'Stock issue', CURRENT_TIMESTAMP - INTERVAL '4' DAY),
    (1007, 1003, 1005, 'OUT', 12, 'Stock issue', CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    (1008, 1004, 1001, 'IN', 30, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1009, 1005, 1001, 'IN', 24, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1010, 1006, 1004, 'IN', 25, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1011, 1007, 1004, 'IN', 12, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1012, 1008, 1004, 'IN', 3, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1013, 1009, 1004, 'IN', 6, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1014, 1010, 1005, 'IN', 2, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1015, 1011, 1001, 'IN', 20, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    (1016, 1012, 1001, 'IN', 10, 'Initial receipt', CURRENT_TIMESTAMP - INTERVAL '20' DAY);

-- ---------------------------------------------------------------- identity sequences (PostgreSQL)
SELECT setval(pg_get_serial_sequence('regions', 'id'), (SELECT max(id) FROM regions));
SELECT setval(pg_get_serial_sequence('site', 'id_site'), (SELECT max(id_site) FROM site));
SELECT setval(pg_get_serial_sequence('supplier', 'id_supplier'), (SELECT max(id_supplier) FROM supplier));
SELECT setval(pg_get_serial_sequence('users', 'id_user'), (SELECT max(id_user) FROM users));
SELECT setval(pg_get_serial_sequence('product', 'id_product'), (SELECT max(id_product) FROM product));
SELECT setval(pg_get_serial_sequence('batch', 'id_batch'), (SELECT max(id_batch) FROM batch));
SELECT setval(pg_get_serial_sequence('stock', 'id_stock'), (SELECT max(id_stock) FROM stock));
SELECT setval(pg_get_serial_sequence('transport_modes', 'id'), (SELECT max(id) FROM transport_modes));
SELECT setval(pg_get_serial_sequence('orders', 'id'), (SELECT max(id) FROM orders));
SELECT setval(pg_get_serial_sequence('order_lines', 'id'), (SELECT max(id) FROM order_lines));
SELECT setval(pg_get_serial_sequence('shipments', 'id'), (SELECT max(id) FROM shipments));
SELECT setval(pg_get_serial_sequence('shipment_lines', 'id'), (SELECT max(id) FROM shipment_lines));
SELECT setval(pg_get_serial_sequence('stock_movements', 'id'), (SELECT max(id) FROM stock_movements));
