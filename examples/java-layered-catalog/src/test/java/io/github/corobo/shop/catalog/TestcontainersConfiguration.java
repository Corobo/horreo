package io.github.corobo.shop.catalog;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * What the tests that start the whole application need: the database and the containers of other add-ons.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(DatabaseConfiguration.class)
public class TestcontainersConfiguration {
}
