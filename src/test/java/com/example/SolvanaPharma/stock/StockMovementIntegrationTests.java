package com.example.SolvanaPharma.stock;

import com.example.SolvanaPharma.batch.Batch;
import com.example.SolvanaPharma.batch.BatchStatus;
import com.example.SolvanaPharma.product.Product;
import com.example.SolvanaPharma.site.Site;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:solvana-stock-movement;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration,classpath:demo/s4"
})
@AutoConfigureMockMvc
@Transactional
class StockMovementIntegrationTests {
    private static final String DEMO_PASSWORD = "SccDemo-Only42!";
    private static final String ADMIN = "admin@scc.example";
    private static final String QUALITY = "quality@scc.example";
    private static final String NORTH_PLANNER = "planner.north@scc.example";
    private static final String NORTH_PHARMACIST = "pharmacy.north@scc.example";
    private static final String SOUTH_PHARMACIST = "pharmacy.south@scc.example";
    private static final String NORTH_STOCK = "/api/v1/sites/401/stock";

    @Autowired private MockMvc mvc;
    @Autowired private EntityManager entityManager;

    private Product product;
    /** 10 units, 4 of them reserved. */
    private Integer usableStock;
    /** 10 units of an expired batch. */
    private Integer expiredStock;
    /** 10 units of a batch in quarantine. */
    private Integer quarantinedStock;

    @BeforeEach
    void createNorthStock() {
        product = save(new Product("Tablets", null, false));
        LocalDate nextYear = LocalDate.now().plusYears(1);

        usableStock = saveStock(saveBatch("USABLE", nextYear, BatchStatus.AVAILABLE), 4);
        expiredStock = saveStock(saveBatch("EXPIRED", LocalDate.now().minusDays(1), BatchStatus.AVAILABLE), 0);
        quarantinedStock = saveStock(saveBatch("QUARANTINED", nextYear, BatchStatus.QUARANTINE), 0);
        flushAndClear();
    }

    // ---------------------------------------------------------------- movements

    @Test
    void recordsMovementsAndUpdatesTheQuantity() throws Exception {
        LocalDateTime before = stock(usableStock).getLastUpdate();

        addMovement(NORTH_PHARMACIST, usableStock, "IN", 10, " Delivery note 12 ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stockId").value(usableStock))
                .andExpect(jsonPath("$.type").value("IN"))
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.reason").value("Delivery note 12"))
                .andExpect(jsonPath("$.userName").value("North Pharmacist Demo"));
        assertThat(stock(usableStock).getQuantity()).isEqualTo(20);
        assertThat(stock(usableStock).getLastUpdate()).isAfter(before);

        addMovement(NORTH_PHARMACIST, usableStock, "OUT", 5, null).andExpect(status().isCreated());
        assertThat(stock(usableStock).getQuantity()).isEqualTo(15);

        addMovement(NORTH_PHARMACIST, usableStock, "ADJUSTMENT", -3, "Broken")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(-3));
        assertThat(stock(usableStock).getQuantity()).isEqualTo(12);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "ADJUSTMENT, -3,   null, reason",
            "ADJUSTMENT, -3,   ' ',  reason",
            "ADJUSTMENT, 0,    Why,  quantity",
            "IN,         0,    null, quantity",
            "OUT,        -2,   null, quantity",
            "IN,         null, null, quantity",
            "TRANSFER,   5,    null, type",
            "null,       5,    null, type"
    })
    void rejectsInvalidMovements(String type, Integer quantity, String reason, String invalidField) throws Exception {
        addMovement(ADMIN, usableStock, type, quantity, reason)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field", contains(invalidField)));
        assertUnchanged(usableStock);
    }

    @Test
    void limitsTheLengthOfTheReason() throws Exception {
        addMovement(ADMIN, usableStock, "IN", 5, "a".repeat(501))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", contains("reason")));
        addMovement(ADMIN, usableStock, "IN", 5, "a".repeat(500)).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\": \"FOO\", \"quantity\": 5}",
            "{\"type\": \"IN\", \"quantity\": 2.5}",
            "{broken"
    })
    void rejectsAnUnreadableBody(String body) throws Exception {
        postAs(ADMIN, movementsUrl(usableStock), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        assertUnchanged(usableStock);
    }

    @Test
    void keepsBlockedBatchesInTheStock() throws Exception {
        for (Integer blockedStock : List.of(expiredStock, quarantinedStock)) {
            addMovement(ADMIN, blockedStock, "OUT", 1, null)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("BATCH_BLOCKED"));
            assertUnchanged(blockedStock);
        }
    }

    @Test
    void allowsTheDestructionOfExpiredUnits() throws Exception {
        addMovement(ADMIN, expiredStock, "ADJUSTMENT", -2, "Destroyed").andExpect(status().isCreated());

        assertThat(stock(expiredStock).getQuantity()).isEqualTo(8);
    }

    @Test
    void neverRemovesReservedUnits() throws Exception {
        addMovement(ADMIN, usableStock, "OUT", 7, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.message").value("Only 6 unit(s) can be removed from this line."));
        assertUnchanged(usableStock);

        addMovement(ADMIN, usableStock, "OUT", 6, null).andExpect(status().isCreated());
        assertThat(stock(usableStock).getQuantity()).isEqualTo(4);
    }

    @Test
    void letsOnlyAdminsAndTheSitePharmacistChangeTheStock() throws Exception {
        for (String email : List.of(SOUTH_PHARMACIST, NORTH_PLANNER, QUALITY)) {
            addMovement(email, usableStock, "IN", 1, null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertUnchanged(usableStock);

        addMovement(ADMIN, usableStock, "IN", 1, null).andExpect(status().isCreated());
    }

    @Test
    void requiresAnExistingLineAndASession() throws Exception {
        addMovement(ADMIN, 9999, "IN", 1, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post(movementsUrl(usableStock)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(movementJson("IN", 1, null)))
                .andExpect(status().is3xxRedirection());
        assertUnchanged(usableStock);
    }

    // ---------------------------------------------------------------- history

    @Test
    void listsMovementsFromTheMostRecent() throws Exception {
        addMovement(ADMIN, usableStock, "IN", 10, null);
        addMovement(ADMIN, usableStock, "OUT", 5, null);
        addMovement(ADMIN, usableStock, "ADJUSTMENT", -3, "Broken");

        getAs(NORTH_PLANNER, movementsUrl(usableStock))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].type", contains("ADJUSTMENT", "OUT", "IN")))
                .andExpect(jsonPath("$[0].userName").value("Administrator Demo"));
        getAs(SOUTH_PHARMACIST, movementsUrl(usableStock)).andExpect(status().isForbidden());
        getAs(ADMIN, movementsUrl(9999)).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- new stock line

    @Test
    void receivesABatchWithItsFirstMovement() throws Exception {
        Integer batchId = newBatch(LocalDate.now().plusYears(1));

        postAs(NORTH_PHARMACIST, NORTH_STOCK, lineJson(batchId, 25, 5))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.siteId").value(401))
                .andExpect(jsonPath("$.batchNumber").value("NEW"))
                .andExpect(jsonPath("$.quantity").value(25))
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.threshold").value(5))
                .andExpect(jsonPath("$.status").value("IN_STOCK"))
                .andExpect(jsonPath("$.lastUpdate").isNotEmpty());

        Integer stockId = entityManager
                .createQuery("select s.idStock from Stock s where s.batch.idBatch = :batchId", Integer.class)
                .setParameter("batchId", batchId).getSingleResult();
        getAs(ADMIN, movementsUrl(stockId))
                .andExpect(jsonPath("$[*].type", contains("IN")))
                .andExpect(jsonPath("$[*].quantity", contains(25)))
                .andExpect(jsonPath("$[*].reason", contains("Reception")));

        // The sum of the movements keeps following the quantity.
        addMovement(ADMIN, stockId, "OUT", 5, null).andExpect(status().isCreated());
        addMovement(ADMIN, stockId, "ADJUSTMENT", -3, "Broken").andExpect(status().isCreated());
        getAs(ADMIN, movementsUrl(stockId)).andExpect(jsonPath("$[*].quantity", contains(-3, 5, 25)));
        assertThat(stock(stockId).getQuantity()).isEqualTo(25 - 5 - 3);
    }

    @Test
    void refusesABatchAlreadyHeldByTheSite() throws Exception {
        Integer batchId = stock(usableStock).getBatch().getIdBatch();

        postAs(ADMIN, NORTH_STOCK, lineJson(batchId, 5, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STOCK_LINE_EXISTS"));
        assertUnchanged(usableStock);
    }

    @Test
    void refusesAnInvalidReception() throws Exception {
        Integer batchId = newBatch(LocalDate.now().plusYears(1));

        postAs(ADMIN, NORTH_STOCK, lineJson(null, 0, -1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", contains("batchId", "quantity", "threshold")));
        postAs(ADMIN, NORTH_STOCK, lineJson(9999, 5, null)).andExpect(status().isNotFound());
        postAs(ADMIN, "/api/v1/sites/9999/stock", lineJson(batchId, 5, null)).andExpect(status().isNotFound());
        postAs(SOUTH_PHARMACIST, NORTH_STOCK, lineJson(batchId, 5, null)).andExpect(status().isForbidden());
        postAs(NORTH_PLANNER, NORTH_STOCK, lineJson(batchId, 5, null)).andExpect(status().isForbidden());
    }

    @Test
    void refusesToReceiveAnExpiredBatch() throws Exception {
        Integer batchId = newBatch(LocalDate.now().minusDays(1));

        postAs(ADMIN, NORTH_STOCK, lineJson(batchId, 5, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BATCH_BLOCKED"));
    }

    // ---------------------------------------------------------------- requests

    private ResultActions addMovement(String email, Integer stockId, String type, Integer quantity, String reason)
            throws Exception {
        return postAs(email, movementsUrl(stockId), movementJson(type, quantity, reason));
    }

    private ResultActions postAs(String email, String url, String json) throws Exception {
        ResultActions result = mvc.perform(post(url).session(signIn(email)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
        flushAndClear();
        return result;
    }

    private ResultActions getAs(String email, String url) throws Exception {
        return mvc.perform(get(url).session(signIn(email)));
    }

    private MockHttpSession signIn(String email) throws Exception {
        var login = mvc.perform(formLogin().userParameter("email").user(email).password(DEMO_PASSWORD)).andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    private String movementsUrl(Integer stockId) {
        return "/api/v1/stocks/" + stockId + "/movements";
    }

    private String movementJson(String type, Integer quantity, String reason) {
        return "{\"type\": %s, \"quantity\": %s, \"reason\": %s}".formatted(quote(type), quantity, quote(reason));
    }

    private String lineJson(Integer batchId, Integer quantity, Integer threshold) {
        return "{\"batchId\": %s, \"quantity\": %s, \"threshold\": %s}".formatted(batchId, quantity, threshold);
    }

    private String quote(String text) {
        return text == null ? null : '"' + text + '"';
    }

    // ---------------------------------------------------------------- data

    /** The line still has its 10 units and no movement was saved. */
    private void assertUnchanged(Integer stockId) {
        assertThat(stock(stockId).getQuantity()).isEqualTo(10);
        assertThat(entityManager
                .createQuery("select count(m) from StockMovement m where m.stock.idStock = :stockId", Long.class)
                .setParameter("stockId", stockId).getSingleResult()).isZero();
    }

    private Stock stock(Integer stockId) {
        return entityManager.find(Stock.class, stockId);
    }

    private Integer newBatch(LocalDate expiryDate) {
        return saveBatch("NEW", expiryDate, BatchStatus.AVAILABLE).getIdBatch();
    }

    private Batch saveBatch(String number, LocalDate expiryDate, BatchStatus status) {
        return save(new Batch(number, null, expiryDate, status, product));
    }

    private Integer saveStock(Batch batch, int reservedQuantity) {
        Stock stock = new Stock(10, null, entityManager.find(Site.class, 401), batch);
        stock.setReservedQuantity(reservedQuantity);
        return save(stock).getIdStock();
    }

    private <T> T save(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    /** Forces the next read to come from the database, as in production. */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
