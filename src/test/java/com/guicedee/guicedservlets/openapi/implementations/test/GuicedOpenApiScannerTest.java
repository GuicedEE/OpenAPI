package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.guicedservlets.openapi.implementations.GuicedOpenApiScanner;
import com.jwebmp.guiced.openapi.tests.ProviderResource;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuicedOpenApiScannerTest {
    @Test
    void explicitClassesTakePrecedenceAndSkipIgnoredAndMissingClasses() {
        var scanner = new GuicedOpenApiScanner();
        var configuration = new SwaggerConfiguration();
        configuration.setResourceClasses(Set.of(
                ProviderResource.class.getName(), GuicedOpenApiScanner.class.getName(), "example.MissingResource"));
        configuration.setResourcePackages(Set.of("example.unrelated"));
        scanner.setConfiguration(configuration);

        assertEquals(Set.of(ProviderResource.class), scanner.classes());
    }
}
