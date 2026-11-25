package io.github.corobo.shop;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Verifies the module boundaries: no cycles between modules, and a module only uses what another one exposes
 * in its own package. Each module also has an {@code ArchitectureTest} for the rules of its internal base.
 */
class ModularityTest {

    @Test
    void modulesRespectTheirBoundaries() {
        ApplicationModules.of(Application.class).verify();
    }
}
