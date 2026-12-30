package com.example.SolvanaPharma.admin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:solvana-data;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration,classpath:demo/s4"
})
@AutoConfigureMockMvc
class ManageDataIntegrationTests {
    private static final String API = "/api/admin/data/";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private MockHttpSession login(String account) throws Exception {
        var result = mvc.perform(formLogin().userParameter("email").user(account + "@scc.example")
                        .password("SccDemo-Only42!"))
                .andExpect(redirectedUrl("/api/me")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, String body)
            throws Exception {
        return mvc.perform(request.session(session).with(csrf()).contentType("application/json").content(body));
    }

    @Test
    void onlyAdminsCanReadAndWritesRequireCsrf() throws Exception {
        var admin = login("admin");
        var pharmacy = login("pharmacy.north");
        mvc.perform(get("/admin/data").session(admin)).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
        mvc.perform(get("/admin/data").session(pharmacy)).andExpect(status().isForbidden());
        mvc.perform(get(API + "csrf").session(admin)).andExpect(jsonPath("$.token").isNotEmpty());
        for (String path : List.of("sites", "regions", "products", "batches", "suppliers",
                "transport-modes", "stocks", "shipments")) {
            mvc.perform(get(API + path).session(admin)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.items").isArray());
            mvc.perform(get(API + path).session(pharmacy)).andExpect(status().isForbidden());
        }
        mvc.perform(post(API + "regions").session(admin)).andExpect(status().isForbidden());
        write(pharmacy, post(API + "regions"), "{}").andExpect(status().isForbidden());
        mvc.perform(get(API + "sites/999").session(admin)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from audit_logs", Integer.class)).isZero();
    }

    @Test
    @Transactional
    void createsBothSiteTypesAndPreservesLegacySites() throws Exception {
        var admin = login("admin");
        String client = """
                {"kind":"CLIENT","name":"Hospital","clientType":"HOSPITAL","regionId":401}
                """;
        write(admin, post(API + "sites"), client.replace("401", "null")).andExpect(status().isBadRequest());
        write(admin, post(API + "sites"), client.replace("401", "999")).andExpect(status().isNotFound());
        write(admin, post(API + "sites"), client).andExpect(status().isCreated());
        write(admin, post(API + "sites"), """
                {"kind":"DISTRIBUTION_CENTER","name":"Central","regionId":402,"capacity":100,"coldStorage":true}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.capacity").value(100));
        jdbc.update("update site set region_id=null where id_site=401");
        write(admin, put(API + "sites/401"), """
                {"kind":"CLIENT","name":"Legacy","clientType":"PHARMACY","active":false}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(get(API + "sites?q=lega").session(admin))
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].id").value(401));
    }

    @Test
    @Transactional
    void createsReferenceDataAndAuditsOnlyEffectiveBatchChanges() throws Exception {
        var admin = login("admin");
        write(admin, post(API + "regions"), "{\"name\":\"West\"}").andExpect(status().isCreated());
        write(admin, post(API + "suppliers"), "{\"name\":\"Lab\"}").andExpect(status().isCreated());
        write(admin, post(API + "transport-modes"), "{\"type\":\"ROAD\"}").andExpect(status().isCreated());
        write(admin, post(API + "products"), "{\"name\":\"Drug\"}").andExpect(status().isCreated());
        int product = jdbc.queryForObject("select id_product from product where name='Drug'", Integer.class);
        String batch = """
                {"name":"Lot A","productId":%d,"status":"AVAILABLE","expiryDate":"2027-01-01"}
                """.formatted(product);
        write(admin, post(API + "batches"), batch).andExpect(status().isCreated());
        int id = jdbc.queryForObject("select id_batch from batch where name='Lot A'", Integer.class);
        String change = batch.replace("AVAILABLE", "QUARANTINE").replace("2027", "2028");
        write(admin, put(API + "batches/" + id), change).andExpect(status().isOk());
        write(admin, put(API + "batches/" + id), change).andExpect(status().isOk());
        mvc.perform(get(API + "batches?status=QUARANTINE&productId=" + product).session(admin))
                .andExpect(jsonPath("$.items[0].expiryDate").value("2028-01-01"));
        assertThat(jdbc.queryForObject("select details from audit_logs where action='UPDATE_BATCH'", String.class))
                .contains("2027-01-01", "2028-01-01", "AVAILABLE", "QUARANTINE");
    }

    @Test
    @Transactional
    void restrictsOperationalEdits() throws Exception {
        var admin = login("admin");
        jdbc.update("insert into product(id_product,name,temperature_sensitive) values(80,'Drug',false)");
        jdbc.update("insert into batch(id_batch,name,status,id_product) values(81,'Lot','AVAILABLE',80)");
        jdbc.update("insert into stock(id_stock,quantity,id_site,batch_id) values(82,25,401,81)");
        jdbc.update("insert into orders(id) values(83)");
        jdbc.update("insert into transport_modes(id,type) values(84,'ROAD')");
        jdbc.update("""
                insert into shipments(id,status,order_id,destination_site_id,transport_mode_id)
                values(85,'PLANNED',83,401,84)
                """);
        write(admin, put(API + "stocks/82"), "{\"threshold\":-1}").andExpect(status().isBadRequest());
        write(admin, put(API + "stocks/82"), "{\"threshold\":10,\"quantity\":100}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(25))
                .andExpect(jsonPath("$.threshold").value(10));
        write(admin, put(API + "shipments/85"), """
                {"numberShip":"S85","cost":15.50,"estimatedArrival":"2027-01-10T10:00","status":"DELIVERED"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.numberShip").value("S85"));
    }

    @Test
    void rollsBackAuditAndRegionOnDuplicateName() throws Exception {
        var admin = login("admin");
        write(admin, put(API + "regions/401"), "{\"name\":\"Demo South\"}")
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select name from regions where id=401", String.class)).isEqualTo("Demo North");
        assertThat(jdbc.queryForObject("select count(*) from audit_logs", Integer.class)).isZero();
    }

    @Test
    @Transactional
    void vueListsAreScopedAndOnlyAdminsCanChangeReferences() throws Exception {
        var pharmacy = login("pharmacy.north");
        var planner = login("planner.north");
        for (var session : List.of(pharmacy, planner)) {
            mvc.perform(get("/api/v1/sites?kind=CLIENT&active=true").session(session))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].regionName").value("Demo North"));
            mvc.perform(get("/api/v1/sites/402").session(session)).andExpect(status().isForbidden());
            write(session, post("/api/v1/products"), "{\"name\":\"Drug\"}").andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/suppliers").session(login("supplier.north")))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(401));
        var admin = login("admin");
        for (String path : List.of("regions", "sites", "products", "batches", "suppliers", "transport-modes")) {
            mvc.perform(get("/api/v1/" + path).session(admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        }
    }

    @Test
    @Transactional
    void availableBatchCanBeReceivedViaStockApi() throws Exception {
        var admin = login("admin");
        write(admin, post("/api/v1/products"), "{\"name\":\"Demo drug\"}").andExpect(status().isCreated());
        int product = jdbc.queryForObject("select id_product from product where name='Demo drug'", Integer.class);
        String input = """
                {"batchNumber":"B-012","expiryDate":"2099-11-30","productId":%d,"status":"AVAILABLE"}
                """.formatted(product);
        write(admin, post("/api/v1/batches"), input).andExpect(status().isCreated());
        write(admin, post("/api/v1/batches"), input).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_BATCH"));
        var pharmacy = login("pharmacy.north");
        mvc.perform(get("/api/v1/batches?status=AVAILABLE&number=b-01").session(pharmacy))
                .andExpect(jsonPath("$[0].productName").value("Demo drug"))
                .andExpect(jsonPath("$[0].batchNumber").value("B-012"));
        int id = jdbc.queryForObject("select id_batch from batch where name='B-012'", Integer.class);
        write(pharmacy, post("/api/v1/sites/401/stock"), "{\"quantity\":7,\"batchId\":" + id + "}")
                .andExpect(status().isCreated());
        write(admin, put("/api/v1/batches/" + id), input.replace("AVAILABLE", "RECALLED"))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("BATCH_RECALLED"));
    }
}
