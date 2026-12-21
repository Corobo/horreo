package io.github.corobo.shop;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;

/**
 * Gets access tokens from the Keycloak test container for the users of the test realm.
 */
public final class AccessTokens {

    private final RestClient client;

    AccessTokens(GenericContainer<?> keycloak) {
        this.client = RestClient.create(KeycloakTestConfiguration.issuerUri(keycloak));
    }

    /** The user's password is the username, as in the realm file. */
    public String bearer(String username) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "password");
        form.add("client_id", KeycloakTestConfiguration.REALM + "-cli");
        form.add("username", username);
        form.add("password", username);
        var token = client.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        return "Bearer " + token.get("access_token").asString();
    }
}
