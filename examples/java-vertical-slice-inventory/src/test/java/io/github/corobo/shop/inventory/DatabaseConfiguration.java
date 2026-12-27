package io.github.corobo.shop.inventory;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The database of the integration tests: one PostgreSQL for the whole build and, in it, a database of its own for
 * each application context.
 */
@TestConfiguration(proxyBeanMethods = false)
public class DatabaseConfiguration {

    /**
     * Not a bean, or Spring Boot would stop it with the first context that closes. It takes 400 connections because
     * each context keeps its pool open.
     */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine")
            .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=400");

    private static final AtomicInteger DATABASES = new AtomicInteger();

    @Bean
    JdbcConnectionDetails postgres() throws SQLException {
        POSTGRES.start();
        var database = "test_" + DATABASES.incrementAndGet();
        try (var connection = POSTGRES.createConnection(""); var statement = connection.createStatement()) {
            statement.execute("create database " + database);
        }
        return new JdbcConnectionDetails() {

            @Override
            public String getJdbcUrl() {
                return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
            }

            @Override
            public String getUsername() {
                return POSTGRES.getUsername();
            }

            @Override
            public String getPassword() {
                return POSTGRES.getPassword();
            }
        };
    }
}
