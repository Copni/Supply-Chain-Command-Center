package com.example.SolvanaPharma.fixtures;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.order.Order;
import com.example.SolvanaPharma.order.OrderStatus;
import com.example.SolvanaPharma.order.OrderType;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.shipment.TransportMode;
import com.example.SolvanaPharma.shipment.TransportType;
import com.example.SolvanaPharma.site.Client;
import com.example.SolvanaPharma.site.ClientType;
import com.example.SolvanaPharma.site.DistributionCenter;
import com.example.SolvanaPharma.site.Region;
import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.stock.MovementType;
import com.example.SolvanaPharma.stock.Stock;
import com.example.SolvanaPharma.stock.StockMovement;
import com.example.SolvanaPharma.supplier.Supplier;
import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.User;
import com.example.SolvanaPharma.user.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public record S3DemoData(
        Clock clock,
        List<User> users,
        List<Stock> stocks,
        List<Order> orders,
        List<Shipment> shipments,
        List<StockMovement> movements
) {
    public static S3DemoData create() {
        Clock clock = Clock.fixed(Instant.parse("2027-01-10T09:00:00Z"), ZoneOffset.UTC);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        Region north = identified(new Region("Demo North"), 1);
        Region south = identified(new Region("Demo South"), 2);
        DistributionCenter hub = site(1, new DistributionCenter("Demo North Hub", null, null, "France", true, 500, true), north, now);
        Client pharmacy = site(2, new Client("Demo North Pharmacy", null, null, "France", true, ClientType.PHARMACY), north, now);
        Client hospital = site(3, new Client("Demo South Hospital", null, null, "France", true, ClientType.HOSPITAL), south, now);
        Client emptyPharmacy = site(4, new Client("Demo South Pharmacy", null, null, "France", true, ClientType.PHARMACY), south, now);

        Supplier northSupplier = new Supplier("Demo North Supply", "SUP-NORTH", "France");
        northSupplier.setIdSupplier(1);
        Supplier southSupplier = new Supplier("Demo South Supply", "SUP-SOUTH", "France");
        southSupplier.setIdSupplier(2);

        LocalDateTime accountCreated = now.minusDays(30);
        User admin = user(1, "Admin", "admin", Role.ADMIN, accountCreated);
        User northPlanner = user(2, "North planner", "planner.north", Role.REGIONAL_PLANNER, accountCreated);
        northPlanner.setRegion(north);
        User southPlanner = user(3, "South planner", "planner.south", Role.REGIONAL_PLANNER, accountCreated);
        southPlanner.setRegion(south);
        User northPharmacist = user(4, "North pharmacist", "pharmacy.north", Role.PHARMACIST, accountCreated);
        northPharmacist.setSite(pharmacy);
        User hospitalPharmacist = user(5, "Hospital pharmacist", "hospital.south", Role.PHARMACIST, accountCreated);
        hospitalPharmacist.setSite(hospital);
        User southPharmacist = user(6, "South pharmacist", "pharmacy.south", Role.PHARMACIST, accountCreated);
        southPharmacist.setSite(emptyPharmacy);
        User quality = user(7, "Quality officer", "quality", Role.QUALITY, accountCreated);
        User supplier = user(8, "Supplier", "supplier.north", Role.SUPPLIER, accountCreated);
        supplier.setSupplier(northSupplier);
        User partner = user(9, "Carrier", "carrier.south", Role.PARTNER, accountCreated);
        partner.setSupplier(southSupplier);
        User inactive = user(10, "Inactive pharmacist", "inactive", Role.PHARMACIST, accountCreated);
        inactive.setSite(pharmacy);
        inactive.setStatus(UserStatus.INACTIVE);

        Product ambient = product(1, "Ambient pack", "PROD-AMBIENT", false);
        Product cold = product(2, "Refrigerated pack", "PROD-COLD", true);
        Product dressing = product(3, "Dressing pack", "PROD-DRESSING", false);
        Batch trace = batch(1, "Network trace batch", "LOT-TRACE", today.plusDays(90), BatchStatus.AVAILABLE, ambient);
        Batch regular = batch(2, "Regular batch", "LOT-REGULAR", today.plusDays(120), BatchStatus.AVAILABLE, ambient);
        Batch nearExpiry = batch(3, "Near-expiry batch", "LOT-SOON", today.plusDays(7), BatchStatus.AVAILABLE, ambient);
        Batch low = batch(4, "Low stock batch", "LOT-LOW", today.plusDays(120), BatchStatus.AVAILABLE, dressing);
        Batch expired = batch(5, "Expired batch", "LOT-EXPIRED", today.minusDays(2), BatchStatus.EXPIRED, ambient);
        Batch recalled = batch(6, "Recalled batch", "LOT-RECALLED", today.plusDays(60), BatchStatus.RECALLED, dressing);
        Batch coldEarly = batch(7, "Early refrigerated batch", "LOT-COLD-EARLY", today.plusDays(3), BatchStatus.AVAILABLE, cold);
        Batch coldLate = batch(8, "Late refrigerated batch", "LOT-COLD-LATE", today.plusDays(50), BatchStatus.AVAILABLE, cold);
        Batch coldHold = batch(9, "Quarantined refrigerated batch", "LOT-COLD-HOLD", today.plusDays(2), BatchStatus.QUARANTINE, cold);

        Stock hubTrace = stock(1, hub, trace, 40, 0, 10, now);
        Stock pharmacyTrace = stock(2, pharmacy, trace, 4, 0, 2, now);
        Stock hospitalTrace = stock(3, hospital, trace, 0, 0, 2, now);
        Stock earlyColdStock = stock(4, hub, coldEarly, 30, 6, 5, now);
        Stock hubAmbient = stock(5, hub, regular, 24, 5, 10, now);
        List<Stock> stocks = List.of(hubTrace, pharmacyTrace, hospitalTrace, earlyColdStock, hubAmbient,
                stock(6, pharmacy, regular, 25, 0, 10, now),
                stock(7, pharmacy, nearExpiry, 12, 0, 10, now),
                stock(8, pharmacy, low, 3, 0, 10, now),
                stock(9, pharmacy, expired, 6, 0, 10, now),
                stock(10, hospital, recalled, 2, 0, 5, now),
                stock(11, hub, coldLate, 20, 0, 5, now),
                stock(12, hub, coldHold, 10, 0, 5, now));

        TransportMode ambientRoad = mode(1, false);
        TransportMode refrigeratedRoad = mode(2, true);
        Order awaitingPlanning = order(1, pharmacy, northSupplier, cold, 25, OrderStatus.CONFIRMED, today, today.plusDays(2));
        Order coldOrder = order(2, pharmacy, northSupplier, cold, 6, OrderStatus.IN_PROGRESS, today.minusDays(1), today.plusDays(2));
        Order transitOrder = order(3, pharmacy, northSupplier, ambient, 8, OrderStatus.SHIPPED, today.minusDays(1), today.plusDays(1));
        Order historicalNorth = order(4, pharmacy, northSupplier, ambient, 10, OrderStatus.DELIVERED, today.minusDays(12), today.minusDays(10));
        Order historicalSouth = order(5, hospital, southSupplier, ambient, 12, OrderStatus.DELIVERED, today.minusDays(9), today.minusDays(7));
        Order plannedSouth = order(6, emptyPharmacy, southSupplier, ambient, 5, OrderStatus.IN_PROGRESS, today, today.plusDays(2));

        List<Shipment> shipments = List.of(
                shipment(1, coldOrder, hub, coldEarly, 6, refrigeratedRoad, ShipmentStatus.PLANNED, today.plusDays(1), now.plusHours(42)),
                shipment(2, transitOrder, hub, regular, 8, ambientRoad, ShipmentStatus.IN_TRANSIT, today, now.plusHours(12)),
                shipment(3, historicalNorth, hub, trace, 10, ambientRoad, ShipmentStatus.DELIVERED, today.minusDays(11), now.minusDays(10)),
                shipment(4, historicalSouth, hub, trace, 12, ambientRoad, ShipmentStatus.DELIVERED, today.minusDays(8), now.minusDays(7)),
                shipment(5, plannedSouth, hub, regular, 5, ambientRoad, ShipmentStatus.PLANNED, today.plusDays(1), now.plusHours(38)));

        List<StockMovement> movements = List.of(
                movement(1, hubTrace, admin, MovementType.IN, 62, "Initial receipt", now.minusDays(15)),
                movement(2, hubTrace, northPlanner, MovementType.OUT, 10, "Dispatch SHIP-3", now.minusDays(11)),
                movement(3, pharmacyTrace, northPharmacist, MovementType.IN, 10, "Receive SHIP-3", now.minusDays(10)),
                movement(4, hubTrace, southPlanner, MovementType.OUT, 12, "Dispatch SHIP-4", now.minusDays(8)),
                movement(5, hospitalTrace, hospitalPharmacist, MovementType.IN, 12, "Receive SHIP-4", now.minusDays(7)),
                movement(6, pharmacyTrace, northPharmacist, MovementType.OUT, 6, "Stock issue", now.minusDays(4)),
                movement(7, hospitalTrace, hospitalPharmacist, MovementType.OUT, 12, "Stock issue", now.minusDays(3)));

        return new S3DemoData(clock,
                List.of(admin, northPlanner, southPlanner, northPharmacist, hospitalPharmacist, southPharmacist,
                        quality, supplier, partner, inactive),
                stocks, List.of(awaitingPlanning, coldOrder, transitOrder, historicalNorth, historicalSouth, plannedSouth),
                shipments, movements);
    }

    /**
     * Builds a read-only Mockito snapshot. Use a new fixture for each test
     * since the returned domain entities are mutable.
     */
    public static <T> JpaRepository<T, Integer> mockReads(List<T> entities, Function<T, Integer> idOf) {
        JpaRepository<T, Integer> repository = mock();
        return stubReads(repository, entities, idOf);
    }

    public static <T, R extends JpaRepository<T, Integer>> R stubReads(
            R repository, List<T> entities, Function<T, Integer> idOf) {
        List<T> snapshot = List.copyOf(entities);
        var byId = snapshot.stream().collect(Collectors.toUnmodifiableMap(idOf, Function.identity()));
        when(repository.findAll()).thenReturn(snapshot);
        when(repository.findById(anyInt()))
                .thenAnswer(call -> Optional.ofNullable(byId.get(call.getArgument(0, Integer.class))));
        return repository;
    }

    private static <T> T identified(T entity, int id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static <T extends Site> T site(int id, T site, Region region, LocalDateTime lastSync) {
        site.setIdSite(id);
        site.setRegion(region);
        site.setLastSyncAt(lastSync);
        return site;
    }

    private static User user(int id, String firstName, String mailbox, Role role, LocalDateTime created) {
        User user = new User("Demo", firstName, mailbox + "@solvana.example", "fixture-only", null, role, UserStatus.ACTIVE);
        user.setIdUser(id);
        user.setCreationDate(created);
        return user;
    }

    private static Product product(int id, String name, String code, boolean cold) {
        Product product = new Product(name, code, cold);
        product.setIdProduct(id);
        return product;
    }

    private static Batch batch(int id, String name, String code, LocalDate expiry, BatchStatus status, Product product) {
        Batch batch = new Batch(name, code, expiry, status, product);
        batch.setIdBatch(id);
        return batch;
    }

    private static Stock stock(int id, Site site, Batch batch, int quantity, int reserved, int threshold, LocalDateTime updated) {
        Stock stock = new Stock(quantity, threshold, site, batch);
        stock.setIdStock(id);
        stock.setReservedQuantity(reserved);
        stock.setLastUpdate(updated);
        return stock;
    }

    private static TransportMode mode(int id, boolean refrigerated) {
        TransportMode mode = identified(new TransportMode(), id);
        mode.setType(TransportType.ROAD);
        mode.setColdChain(refrigerated);
        return mode;
    }

    private static Order order(int id, Site destination, Supplier supplier, Product product, int quantity,
                               OrderStatus status, LocalDate date, LocalDate wantedDate) {
        Order order = identified(new Order(), id);
        order.setNumberOrder("ORDER-" + id);
        order.setType(OrderType.RESTOCK);
        order.setStatus(status);
        order.setDate(date);
        order.setWantedDate(wantedDate);
        order.setDestination(destination);
        order.getSuppliers().add(supplier);
        identified(order.addLine(product, quantity, null), id);
        return order;
    }

    private static Shipment shipment(int id, Order order, DistributionCenter origin, Batch batch, int quantity,
                                     TransportMode mode, ShipmentStatus status, LocalDate departure, LocalDateTime arrival) {
        Shipment shipment = identified(new Shipment(), id);
        shipment.setNumberShip("SHIP-" + id);
        shipment.setOrigin(origin);
        shipment.setDestination(order.getDestination());
        shipment.setTransportMode(mode);
        shipment.setStatus(status);
        shipment.setDate(departure);
        shipment.setEstimatedArrival(arrival);
        identified(shipment.addLine(batch, quantity), id);
        order.addShipment(shipment);
        return shipment;
    }

    private static StockMovement movement(int id, Stock stock, User user, MovementType type, int quantity,
                                          String reason, LocalDateTime date) {
        return identified(new StockMovement(stock, user, type, quantity, reason, date), id);
    }
}
