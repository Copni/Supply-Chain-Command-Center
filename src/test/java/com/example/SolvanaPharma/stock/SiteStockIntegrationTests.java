package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.order.Order;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.shipment.Shipment;
import com.example.SolvanaPharma.shipment.ShipmentStatus;
import com.example.SolvanaPharma.shipment.TransportMode;
import com.example.SolvanaPharma.shipment.TransportType;
import com.example.SolvanaPharma.site.Site;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:solvana-site-stock;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration,classpath:demo/s4"
})
@AutoConfigureMockMvc
@Transactional
class SiteStockIntegrationTests {
    private static final String DEMO_PASSWORD = "SccDemo-Only42!";
    private static final String ADMIN = "admin@scc.example";

    // Sites of the demo accounts. The south site has no stock.
    private static final String NORTH_STOCK = "/api/v1/sites/401/stock";
    private static final String SOUTH_STOCK = "/api/v1/sites/402/stock";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager entityManager;

    private Site north;
    private Product vaccine;
    private Stock laterStock;

    @BeforeEach
    void createNorthStock() {
        north = entityManager.find(Site.class, 401);
        vaccine = save(new Product("Vaccine", null, true));
        Product tablets = save(new Product("Tablets", null, false));

        LocalDate today = LocalDate.now();
        // Saved in a mixed order to check the sort.
        laterStock = saveStock("LATER", tablets, today.plusYears(1), 100);
        laterStock.setReservedQuantity(30);
        saveStock("EXPIRED", tablets, today.minusDays(5), 20);
        saveStock("SOON", vaccine, today.plusDays(10), 40);

        flushAndClear();
    }

    @Test
    void returnsLinesSortedByExpiryDateWithTheirSummary() throws Exception {
        getAs(ADMIN, NORTH_STOCK)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteId").value(401))
                .andExpect(jsonPath("$.siteName").value("Demo North Pharmacy"))
                .andExpect(jsonPath("$.stale").value(true))
                .andExpect(jsonPath("$.lines[*].batchNumber", contains("EXPIRED", "SOON", "LATER")))
                .andExpect(jsonPath("$.lines[*].status", contains("EXPIRED", "EXPIRING_SOON", "IN_STOCK")))
                .andExpect(jsonPath("$.lines[*].available", contains(0, 40, 70)))
                .andExpect(jsonPath("$.summary.batchCount").value(3))
                .andExpect(jsonPath("$.summary.availableUnits").value(110))
                .andExpect(jsonPath("$.summary.expiringSoon").value(1))
                .andExpect(jsonPath("$.summary.expired").value(1))
                .andExpect(jsonPath("$.summary.lowStock").value(0));
    }

    @Test
    void filtersLinesWithoutChangingTheSummary() throws Exception {
        getAs(ADMIN, NORTH_STOCK + "?status=EXPIRED")
                .andExpect(jsonPath("$.lines[*].batchNumber", contains("EXPIRED")))
                .andExpect(jsonPath("$.summary.batchCount").value(3))
                .andExpect(jsonPath("$.summary.availableUnits").value(110));
        getAs(ADMIN, NORTH_STOCK + "?coldChain=false")
                .andExpect(jsonPath("$.lines[*].batchNumber", contains("EXPIRED", "LATER")));
        getAs(ADMIN, NORTH_STOCK + "?productId=" + vaccine.getIdProduct())
                .andExpect(jsonPath("$.lines[*].batchNumber", contains("SOON")));
    }

    @Test
    void returnsAnEmptyListForASiteWithoutStock() throws Exception {
        getAs(ADMIN, SOUTH_STOCK)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines", hasSize(0)))
                .andExpect(jsonPath("$.incomingDeliveries", hasSize(0)))
                .andExpect(jsonPath("$.summary.batchCount").value(0));
    }

    @Test
    void listsOnlyDeliveriesStillOnTheirWay() throws Exception {
        Order order = new Order();
        order.setNumberOrder("ORD-1");
        save(order);
        TransportMode truck = new TransportMode();
        truck.setType(TransportType.ROAD);
        truck.setColdChain(true);
        save(truck);
        Batch batch = entityManager.find(Stock.class, laterStock.getIdStock()).getBatch();

        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);
        saveShipment("SHIP-DELAYED", ShipmentStatus.DELAYED, tomorrow.plusDays(1), order, truck, batch);
        saveShipment("SHIP-TRANSIT", ShipmentStatus.IN_TRANSIT, tomorrow, order, truck, batch);
        saveShipment("SHIP-PLANNED", ShipmentStatus.PLANNED, tomorrow.plusDays(2), order, truck, batch);
        saveShipment("SHIP-DELIVERED", ShipmentStatus.DELIVERED, tomorrow, order, truck, batch);
        saveShipment("SHIP-CANCELLED", ShipmentStatus.CANCELLED, tomorrow, order, truck, batch);
        flushAndClear();

        getAs(ADMIN, NORTH_STOCK)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomingDeliveries[*].number",
                        contains("SHIP-TRANSIT", "SHIP-DELAYED", "SHIP-PLANNED")))
                .andExpect(jsonPath("$.incomingDeliveries[0].orderNumber").value("ORD-1"))
                .andExpect(jsonPath("$.incomingDeliveries[0].originSiteId").isEmpty())
                .andExpect(jsonPath("$.incomingDeliveries[0].destinationSiteId").value(401))
                .andExpect(jsonPath("$.incomingDeliveries[0].transportType").value("ROAD"))
                .andExpect(jsonPath("$.incomingDeliveries[0].coldChain").value(true))
                .andExpect(jsonPath("$.incomingDeliveries[0].lineCount").value(2));
    }

    @ParameterizedTest
    @CsvSource({
            "admin,          200, 200",
            "quality,        200, 200",
            "pharmacy.north, 200, 403",
            "planner.north,  200, 403",
            "supplier.north, 403, 403",
            "carrier.south,  403, 403"
    })
    void limitsEachRoleToItsSites(String mailbox, int northStatus, int southStatus) throws Exception {
        String email = mailbox + "@scc.example";

        getAs(email, NORTH_STOCK).andExpect(status().is(northStatus));
        getAs(email, SOUTH_STOCK).andExpect(status().is(southStatus));
    }

    @Test
    void returnsOneLineWithTheSameScope() throws Exception {
        String url = "/api/v1/stocks/" + laterStock.getIdStock();

        getAs("pharmacy.north@scc.example", url)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batchNumber").value("LATER"))
                .andExpect(jsonPath("$.productName").value("Tablets"))
                .andExpect(jsonPath("$.available").value(70));
        getAs("pharmacy.south@scc.example", url).andExpect(status().isForbidden());
    }

    @Test
    void describesErrorsWithTheCommonBody() throws Exception {
        getAs(ADMIN, "/api/v1/sites/9999/stock")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/v1/sites/9999/stock"));
        getAs(ADMIN, "/api/v1/stocks/9999")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        getAs("pharmacy.north@scc.example", SOUTH_STOCK)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        getAs(ADMIN, NORTH_STOCK + "?status=FOO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
    }

    @Test
    void redirectsToLoginWithoutASession() throws Exception {
        mvc.perform(get(NORTH_STOCK))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private ResultActions getAs(String email, String url) throws Exception {
        var login = mvc.perform(formLogin().userParameter("email").user(email).password(DEMO_PASSWORD)).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        return mvc.perform(get(url).session(session));
    }

    private Stock saveStock(String batchNumber, Product product, LocalDate expiryDate, int quantity) {
        Batch batch = save(new Batch(batchNumber, null, expiryDate, BatchStatus.AVAILABLE, product));
        return save(new Stock(quantity, null, north, batch));
    }

    private void saveShipment(String number, ShipmentStatus status, LocalDateTime estimatedArrival,
                              Order order, TransportMode transportMode, Batch batch) {
        Shipment shipment = new Shipment();
        shipment.setNumberShip(number);
        shipment.setStatus(status);
        shipment.setEstimatedArrival(estimatedArrival);
        shipment.setOrder(order);
        shipment.setDestination(entityManager.find(Site.class, 401));
        shipment.setTransportMode(transportMode);
        shipment.addLine(batch, 5);
        shipment.addLine(batch, 10);
        save(shipment);
    }

    private <T> T save(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    /** Forces the next request to read from the database, as in production. */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
