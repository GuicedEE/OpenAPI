// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.guicedservlets.openapi.implementations.GuicedOpenApiScanner;
import com.jwebmp.guiced.openapi.tests.ProviderResource;
import com.jwebmp.guiced.openapi.tests.ScannerDiscovery;
import com.jwebmp.guiced.openapi.tests.ScannerDiscovery.ApplicationResource;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuicedOpenApiScannerTest {
    @Test
    void explicitClassesTakePrecedenceAndSkipIgnoredAndMissingClasses() {
        var scanner = new GuicedOpenApiScanner();
        var configuration = new SwaggerConfiguration();
        configuration.setResourceClasses(Set.of(
                ProviderResource.class.getName(), GuicedOpenApiScanner.class.getName(), "example.MissingResource", " "));
        configuration.setResourcePackages(Set.of("example.unrelated"));
        scanner.setConfiguration(configuration);

        assertEquals(Set.of(ProviderResource.class), scanner.classes());
    }

    @Test
    void spiDiscoveryFiltersRegisteredClassesAndPackages() {
        String property = "GUICEDEE_DISCOVERY_MODE";
        String previousMode = System.setProperty(property, "spi");
        try {
            var scanner = new GuicedOpenApiScanner();
            var configuration = new SwaggerConfiguration().resourceClasses(Set.of()).resourcePackages(Set.of());
            scanner.setConfiguration(configuration);

            var discovered = scanner.classes();
            assertTrue(discovered.contains(ProviderResource.class));
            assertTrue(discovered.contains(ApplicationResource.class));
            assertFalse(discovered.contains(ScannerDiscovery.class));

            configuration.setResourcePackages(Set.of(
                    ProviderResource.class.getPackageName(), GuicedOpenApiScanner.class.getPackageName()));
            assertEquals(Set.of(ProviderResource.class, ApplicationResource.class), scanner.classes());

            configuration.setResourcePackages(Set.of("example.unrelated", "io.swagger.v3.rest"));
            assertTrue(scanner.classes().isEmpty());
        } finally {
            if (previousMode == null) {
                System.clearProperty(property);
            } else {
                System.setProperty(property, previousMode);
            }
        }
    }
}
