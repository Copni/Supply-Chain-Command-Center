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
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:solvana-users;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration,classpath:demo/s4"
})
@AutoConfigureMockMvc
class ManageUsersIntegrationTests {
    private static final String API = "/api/admin/users";
    private static final String ADMIN = "admin@scc.example";
    private static final String PASSWORD = "SccDemo-Only42!";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private MockHttpSession login(String email) throws Exception {
        var result = mvc.perform(formLogin().userParameter("email").user(email).password(PASSWORD))
                .andExpect(redirectedUrl("/api/me")).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private int id(String email) {
        return jdbc.queryForObject("select id_user from users where email=?", Integer.class, email);
    }

    private ResultActions write(MockHttpSession session, MockHttpServletRequestBuilder request, String body)
            throws Exception {
        return mvc.perform(request.session(session).with(csrf()).contentType("application/json").content(body));
    }

    private String profile(String email, String role, String scope) {
        return """
                {"firstName":"Alice","lastName":"Martin","email":"%s","role":"%s"%s}
                """.formatted(email, role, scope);
    }

    private ResultActions create(MockHttpSession admin, String email, String role, String scope) throws Exception {
        return write(admin, post(API), """
                {"profile":%s,"password":"%s"}
                """.formatted(profile(email, role, scope), PASSWORD));
    }

    private ResultActions update(MockHttpSession session, String email, String role, String scope) throws Exception {
        return write(session, put(API + "/" + id(email)), """
                {"profile":%s,"version":0}
                """.formatted(profile(email, role, scope)));
    }

    @Test
    void requiresAdminAndCsrf() throws Exception {
        var admin = login(ADMIN);
        var other = login("quality@scc.example");
        mvc.perform(get("/admin/users").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/admin/users").session(other)).andExpect(status().isForbidden());
        mvc.perform(get(API).session(other)).andExpect(status().isForbidden());
        mvc.perform(get(API)).andExpect(redirectedUrl("/login"));
        mvc.perform(post(API).session(admin)).andExpect(status().isForbidden());
        create(other, "blocked@scc.example", "ADMIN", "").andExpect(status().isForbidden());
        mvc.perform(get(API + "/99999").session(admin)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void createsAllRolesWithUsableCredentialsAndPrivateAudits() throws Exception {
        var admin = login(ADMIN);
        for (String role : List.of("ADMIN", "PHARMACIST", "REGIONAL_PLANNER", "SUPPLIER", "PARTNER", "QUALITY")) {
            String scope = switch (role) {
                case "PHARMACIST" -> ",\"siteId\":401";
                case "REGIONAL_PLANNER" -> ",\"regionId\":401,\"siteId\":401";
                case "SUPPLIER", "PARTNER" -> ",\"supplierId\":401";
                default -> "";
            };
            String email = role + "@new.example";
            var result = create(admin, email, role, scope).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.profile.role").value(role))
                    .andReturn().getResponse().getContentAsString();
            assertThat(result).doesNotContain("password", PASSWORD, "$2");
            mvc.perform(get("/api/me").session(login(email))).andExpect(jsonPath("$.role").value(role));
        }
        var audits = jdbc.queryForList("select details from audit_logs where action='USER_CREATED'", String.class);
        assertThat(audits).hasSize(6).allSatisfy(details -> assertThat(details).doesNotContain(PASSWORD, "$2"));
        mvc.perform(get(API + "?q=martin&role=PHARMACIST&siteId=401&status=ACTIVE").session(admin))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    @Transactional
    void validatesScopeAndEmail() throws Exception {
        jdbc.update("update site set active=false where id_site=402");
        var admin = login(ADMIN);
        create(admin, "INACTIVE@scc.example", "QUALITY", "").andExpect(status().isConflict());
        create(admin, "invalid", "ADMIN", "").andExpect(status().isBadRequest());
        create(admin, "a@example.org", "PHARMACIST", "").andExpect(status().isBadRequest());
        create(admin, "a@example.org", "PARTNER", ",\"supplierId\":999").andExpect(status().isBadRequest());
        create(admin, "a@example.org", "ADMIN", ",\"supplierId\":401").andExpect(status().isBadRequest());
        create(admin, "a@example.org", "REGIONAL_PLANNER", ",\"regionId\":401,\"siteId\":402")
                .andExpect(status().isBadRequest());
        create(admin, "a@example.org", "PHARMACIST", ",\"siteId\":402").andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    void changesScopeAndRejectsStaleUpdatesAndPreviousRole() throws Exception {
        var admin = login(ADMIN);
        String email = "pharmacy.north@scc.example";
        var pharmacist = login(email);
        update(admin, email, "PARTNER", ",\"supplierId\":402").andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.siteId").doesNotExist())
                .andExpect(jsonPath("$.profile.supplierId").value(402))
                .andExpect(jsonPath("$.version").value(1));
        update(admin, email, "ADMIN", "").andExpect(status().isConflict());
        mvc.perform(get("/api/me").session(pharmacist)).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select details from audit_logs where target_id=?", String.class, id(email)))
                .contains("PHARMACIST", "PARTNER");
    }

    @Test
    @Transactional
    void disablesExistingSessionsAndAllowsReactivation() throws Exception {
        var admin = login(ADMIN);
        String email = "pharmacy.north@scc.example";
        var pharmacy = login(email);
        String path = API + "/" + id(email);
        write(admin, post(path + "/deactivate"), "{\"version\":0}").andExpect(status().isBadRequest());
        write(admin, post(path + "/deactivate"), "{\"version\":0,\"reason\":\"Leave\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/me").session(pharmacy)).andExpect(status().isForbidden());
        mvc.perform(formLogin().userParameter("email").user(email).password(PASSWORD))
                .andExpect(redirectedUrl("/login?error"));
        write(admin, post(path + "/reactivate"), "{\"version\":1}").andExpect(status().isOk());
        login(email);
        write(admin, post(API + "/" + id("pending@scc.example") + "/reactivate"), "{\"version\":0}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        login("pending@scc.example");
    }

    @Test
    void protectsSelfAndLastAdministrator() throws Exception {
        var admin = login(ADMIN);
        write(admin, post(API + "/" + id(ADMIN) + "/deactivate"), "{\"version\":0,\"reason\":\"Leave\"}")
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("SELF_DEACTIVATION"));
        update(admin, ADMIN, "QUALITY", "").andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("LAST_ADMIN"));
    }

    @Test
    @Transactional
    void paginatesSearchResults() throws Exception {
        var admin = login(ADMIN);
        for (int i = 1; i <= 21; i++) {
            jdbc.update("""
                    insert into users(first_name,last_name,email,password,role,status,creation_date)
                    values ('Page','Test',?,'unused','QUALITY','ACTIVE',current_timestamp)
                    """, "page" + i + "@example.org");
        }
        mvc.perform(get(API + "?q=Page").session(admin))
                .andExpect(jsonPath("$.items.length()").value(20)).andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get(API + "?q=Page&page=1").session(admin))
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void rollsBackAccountWhenAuditFails() throws Exception {
        var admin = login(ADMIN);
        jdbc.execute("alter table audit_logs add constraint reject_create check (action <> 'USER_CREATED')");
        try {
            create(admin, "rollback@example.org", "QUALITY", "").andExpect(status().isInternalServerError());
            assertThat(jdbc.queryForObject("select count(*) from users where email='rollback@example.org'",
                    Integer.class)).isZero();
        } finally {
            jdbc.execute("alter table audit_logs drop constraint reject_create");
        }
    }

    @Test
    void concurrentCreationsUseOneCanonicalEmail() throws Exception {
        var first = login(ADMIN);
        var second = login(ADMIN);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CyclicBarrier(2);
            var upper = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return create(first, "RACE@example.org", "QUALITY", "").andReturn().getResponse().getStatus();
            });
            var lower = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return create(second, "race@example.org", "QUALITY", "").andReturn().getResponse().getStatus();
            });
            assertThat(List.of(upper.get(15, TimeUnit.SECONDS), lower.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
            assertThat(jdbc.queryForObject("select count(*) from users where lower(email)='race@example.org'",
                    Integer.class)).isOne();
        } finally {
            jdbc.update("delete from audit_logs where target_id in (select id_user from users where email='race@example.org')");
            jdbc.update("delete from users where email='race@example.org'");
        }
    }

    @Test
    void concurrentDeactivationsKeepOneAdmin() throws Exception {
        String second = "second@example.org";
        var firstSession = login(ADMIN);
        create(firstSession, second, "ADMIN", "").andExpect(status().isCreated());
        int firstId = id(ADMIN);
        int secondId = id(second);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var secondSession = login(second);
            var start = new CyclicBarrier(2);
            var first = executor.submit(() -> deactivateAtBarrier(start, firstSession, secondId));
            var other = executor.submit(() -> deactivateAtBarrier(start, secondSession, firstId));
            var responses = List.of(first.get(15, TimeUnit.SECONDS), other.get(15, TimeUnit.SECONDS));
            assertThat(responses).containsOnlyOnce(200).containsAnyOf(403, 422);
            assertThat(jdbc.queryForObject("select count(*) from users where role='ADMIN' and status='ACTIVE'",
                    Integer.class)).isOne();
        } finally {
            jdbc.update("delete from audit_logs where author_id=? or target_id=?", secondId, secondId);
            jdbc.update("delete from users where id_user=?", secondId);
            jdbc.update("update users set status='ACTIVE', version=0 where id_user=?", firstId);
        }
    }

    private int deactivateAtBarrier(CyclicBarrier start, MockHttpSession session, int target) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return write(session, post(API + "/" + target + "/deactivate"), "{\"version\":0,\"reason\":\"Leave\"}")
                .andReturn().getResponse().getStatus();
    }

    @Test
    @Transactional
    void vueUsesFlatAccountsAndVersionsOnEveryChange() throws Exception {
        var admin = login(ADMIN);
        String url = "/api/v1/users";
        String email = "vue@example.org";
        String input = """
                {"firstName":"Alice","lastName":"Martin","email":"vue@example.org",
                 "role":"PHARMACIST","siteId":401,"initialPassword":"SccDemo-Only42!"}
                """;
        write(admin, post(url), input.replace(PASSWORD, "short")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("initialPassword"));
        write(admin, post(url), input).andExpect(status().isCreated())
                .andExpect(jsonPath("$.siteName").value("Demo North Pharmacy"))
                .andExpect(jsonPath("$.version").value(0)).andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.initialPassword").doesNotExist());
        write(admin, post(url), input).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
        mvc.perform(get(url + "?q=vue&role=PHARMACIST").session(admin))
                .andExpect(jsonPath("$[0].email").value(email));
        String target = url + "/" + id(email);
        String update = """
                {"firstName":"Alice","lastName":"Martin","email":"vue@example.org",
                 "role":"REGIONAL_PLANNER","regionId":402,"version":0}
                """;
        write(admin, put(target), update).andExpect(status().isOk())
                .andExpect(jsonPath("$.regionName").value("Demo South")).andExpect(jsonPath("$.version").value(1));
        write(admin, put(target), update).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_USER"));
        write(admin, post(target + "/deactivate"), "{\"version\":1,\"reason\":\"Leave\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        write(admin, post(target + "/reset-password"), "{\"newPassword\":\"NewDemoPass-42!\"}")
                .andExpect(status().is(422));
        write(admin, post(target + "/reactivate"), "{\"version\":2}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @Transactional
    void passwordResetIsAdminOnlyAndAuditedWithoutCredentials() throws Exception {
        var admin = login(ADMIN);
        String email = "pharmacy.north@scc.example";
        String path = "/api/v1/users/" + id(email) + "/reset-password";
        String body = "{\"newPassword\":\"NewDemoPass-42!\",\"version\":0}";
        write(login(email), post(path), body).andExpect(status().isForbidden());
        write(admin, post(path), body.replace("NewDemoPass-42!", "short")).andExpect(status().isBadRequest());
        write(admin, post(path), body).andExpect(status().isNoContent());
        mvc.perform(formLogin().userParameter("email").user(email).password(PASSWORD))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin().userParameter("email").user(email).password("NewDemoPass-42!"))
                .andExpect(redirectedUrl("/api/me"));
        assertThat(jdbc.queryForObject("select details from audit_logs where action='PASSWORD_RESET'", String.class))
                .doesNotContain("NewDemoPass-42!", "$2");
    }
}
