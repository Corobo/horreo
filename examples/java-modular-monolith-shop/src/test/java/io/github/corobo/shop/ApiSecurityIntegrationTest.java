package io.github.corobo.shop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Proves the security of the API with real tokens from Keycloak: issuer, signature, audience and the mapping of realm roles.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, KeycloakTestConfiguration.class})
class ApiSecurityIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    AccessTokens tokens;

    private String manager;
    private String user;

    @BeforeEach
    void getTokens() {
        manager = tokens.bearer("inventory-manager");
        user = tokens.bearer("user");
    }

    @Test
    void theApiNeedsAValidToken() {
        assertThat(mvc.get().uri("/stock/{sku}", "MUG-1")).hasStatus(HttpStatus.UNAUTHORIZED)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.get().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aTokenIssuedForSomethingElseIsRefused() {
        assertThat(mvc.get().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, tokens.idToken("user")))
                .hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void countingStockNeedsTheManagerRole() {
        assertThat(mvc.put().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.put().uri("/stock/{sku}", "MUG-1").header(HttpHeaders.AUTHORIZATION, manager)
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatusOk();
    }
}
