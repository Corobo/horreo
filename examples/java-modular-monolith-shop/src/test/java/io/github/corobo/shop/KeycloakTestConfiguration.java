package io.github.corobo.shop;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * Keycloak with the realm of {@code src/test/resources/keycloak}, the same one compose imports. The application
 * validates tokens against it. Only tests that send real tokens import this class.
 */
@TestConfiguration(proxyBeanMethods = false)
public class KeycloakTestConfiguration {

    static final String REALM = "shop";

    @Bean
    GenericContainer<?> keycloak() {
        return new GenericContainer<>("quay.io/keycloak/keycloak:26.8.2")
                .withCommand("start-dev", "--import-realm")
                .withCopyFileToContainer(MountableFile.forClasspathResource("keycloak/" + REALM + "-realm.json"),
                        "/opt/keycloak/data/import/" + REALM + "-realm.json")
                .withExposedPorts(8080)
                .waitingFor(Wait.forHttp("/realms/" + REALM).withStartupTimeout(Duration.ofMinutes(5)));
    }

    @Bean
    DynamicPropertyRegistrar keycloakIssuer(@Qualifier("keycloak") GenericContainer<?> keycloak) {
        return registry -> registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> issuerUri(keycloak));
    }

    @Bean
    AccessTokens accessTokens(@Qualifier("keycloak") GenericContainer<?> keycloak) {
        return new AccessTokens(keycloak);
    }

    static String issuerUri(GenericContainer<?> keycloak) {
        return "http://%s:%d/realms/%s".formatted(keycloak.getHost(), keycloak.getMappedPort(8080), REALM);
    }
}
