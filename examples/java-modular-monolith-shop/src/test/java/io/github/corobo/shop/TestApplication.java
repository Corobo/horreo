package io.github.corobo.shop;

import org.springframework.boot.SpringApplication;

public class TestApplication {

    public static void main(String[] args) {
        SpringApplication.from(Application::main).with(TestcontainersConfiguration.class, KeycloakTestConfiguration.class).run(args);
    }
}
