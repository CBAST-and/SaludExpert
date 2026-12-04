package com.saludxpert;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Verifica que los recursos que usa la ventana de arranque estén empaquetados. */
class ResourcesTest {

    private static final List<String> REQUIRED = List.of(
            "/com/saludxpert/images/sxp_logo.png",
            "/com/saludxpert/css/tokens.css",
            "/com/saludxpert/css/theme.css");

    @Test
    void requiredResourcesArePresent() {
        for (final String path : REQUIRED) {
            assertNotNull(ResourcesTest.class.getResource(path), "Falta el recurso: " + path);
        }
    }
}
