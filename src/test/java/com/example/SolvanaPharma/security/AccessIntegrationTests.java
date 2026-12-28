package com.example.SolvanaPharma.security;

import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.UserRepository;
import com.example.SolvanaPharma.user.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:solvana-access;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.locations=classpath:db/migration,classpath:demo/s4"
})
@AutoConfigureMockMvc
@Transactional
class AccessIntegrationTests {
    private static final String DEMO_PASSWORD = "SccDemo-Only42!";

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private EntityManager entityManager;
    @Autowired private AccountAccess access;

    @Test
    void signsInWithEmailAndReturnsOnlySessionDetails() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        MockHttpSession session = signIn("pharmacy.north@scc.example");
        mvc.perform(get("/api/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("pharmacy.north@scc.example"))
                .andExpect(jsonPath("$.role").value("PHARMACIST"))
                .andExpect(jsonPath("$.siteId").value(401))
                .andExpect(jsonPath("$.password").doesNotExist());

        entityManager.clear();
        assertThat(users.findByEmail("pharmacy.north@scc.example").orElseThrow().getLastLogin()).isNotNull();
        assertThat(((AccountPrincipal) context(session).getAuthentication().getPrincipal()).getPassword()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"inactive", "pending", "unassigned", "unknown"})
    void rejectsAccountsThatCannotSignIn(String mailbox) throws Exception {
        mvc.perform(formLogin().userParameter("email").user(mailbox + "@scc.example").password(DEMO_PASSWORD))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void rejectsWrongPasswordAndRequiresCsrfForTheLoginForm() throws Exception {
        mvc.perform(formLogin().userParameter("email").user("admin@scc.example").password("incorrect"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
        mvc.perform(post("/login").param("email", "admin@scc.example").param("password", DEMO_PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(unauthenticated());
    }

    @Test
    void rotatesTheSessionAtLoginAndInvalidatesItAtLogout() throws Exception {
        var previousSession = new MockHttpSession();
        String oldId = previousSession.getId();
        var result = mvc.perform(post("/login").session(previousSession)
                        .with(csrf())
                        .with(request -> {
                            request.setRequestedSessionId(oldId);
                            request.setRequestedSessionIdValid(true);
                            return request;
                        })
                        .param("email", "admin@scc.example").param("password", DEMO_PASSWORD))
                .andExpect(authenticated())
                .andReturn();

        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session.getId()).isNotEqualTo(oldId);
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(unauthenticated());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void deniesExistingSessionsAfterDeactivationOrRoleChange() throws Exception {
        var pharmacistSession = signIn("pharmacy.north@scc.example");
        users.findByEmail("pharmacy.north@scc.example").orElseThrow().setStatus(UserStatus.INACTIVE);
        var plannerSession = signIn("planner.north@scc.example");
        users.findByEmail("planner.north@scc.example").orElseThrow().setRole(Role.ADMIN);
        entityManager.flush();

        mvc.perform(get("/api/me").session(pharmacistSession)).andExpect(status().isForbidden());
        mvc.perform(get("/api/me").session(plannerSession)).andExpect(status().isForbidden());
    }

    @Test
    void enforcesSiteAndRegionScopesWithTheAuthenticatedAccount() throws Exception {
        Site north = entityManager.find(Site.class, 401);
        Site south = entityManager.find(Site.class, 402);

        withAccount("pharmacy.north@scc.example", () -> {
            access.requireSiteAccess(north);
            assertThatThrownBy(() -> access.requireSiteAccess(south)).isInstanceOf(AccessDeniedException.class);
        });
        withAccount("planner.north@scc.example", () -> {
            access.requireRegionAccess(401);
            access.requireSiteAccess(north);
            assertThatThrownBy(() -> access.requireRegionAccess(402)).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(() -> access.requireSiteAccess(south)).isInstanceOf(AccessDeniedException.class);
        });
    }

    @Test
    void limitsPartnersToTheirSupplierAndRecallAuthorityToQuality() throws Exception {
        withAccount("supplier.north@scc.example", () -> {
            access.requireSupplierAccess(401);
            assertThatThrownBy(() -> access.requireSupplierAccess(402)).isInstanceOf(AccessDeniedException.class);
        });
        withAccount("carrier.south@scc.example", () -> {
            access.requireSupplierAccess(402);
            assertThatThrownBy(() -> access.requireSupplierAccess(401)).isInstanceOf(AccessDeniedException.class);
        });
        withAccount("admin@scc.example", () -> {
            access.requireSupplierAccess(402);
            access.requireSiteAccess(entityManager.find(Site.class, 402));
            assertThatThrownBy(access::requireRecallAuthority).isInstanceOf(AccessDeniedException.class);
        });
        withAccount("quality@scc.example", access::requireRecallAuthority);
    }

    private MockHttpSession signIn(String email) throws Exception {
        var result = mvc.perform(formLogin().userParameter("email").user(email).password(DEMO_PASSWORD))
                .andExpect(redirectedUrl("/api/me"))
                .andExpect(authenticated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private void withAccount(String email, Runnable check) throws Exception {
        var session = signIn(email);
        SecurityContextHolder.setContext(context(session));
        try {
            check.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private SecurityContext context(MockHttpSession session) {
        return (SecurityContext) session.getAttribute(SPRING_SECURITY_CONTEXT_KEY);
    }
}
