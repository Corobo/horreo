package io.github.corobo.shop;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;

/**
 * Gets tokens from the Keycloak test container for the users of the test realm.
 */
public final class AccessTokens {

    private final RestClient client;

    AccessTokens(GenericContainer<?> keycloak) {
        this.client = RestClient.create(KeycloakTestConfiguration.issuerUri(keycloak));
    }

    /** An access token. The user's password is the username, as in the realm file. */
    public String bearer(String username) {
        return token(username, "access_token");
    }

    /** An ID token: it is for the client that signed the user in, so its audience is not this service. */
    public String idToken(String username) {
        return token(username, "id_token");
    }

    private String token(String username, String kind) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "password");
        form.add("client_id", KeycloakTestConfiguration.REALM + "-cli");
        form.add("scope", "openid");
        form.add("username", username);
        form.add("password", username);
        var token = client.post().uri("/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        return "Bearer " + token.get(kind).asString();
    }
}
