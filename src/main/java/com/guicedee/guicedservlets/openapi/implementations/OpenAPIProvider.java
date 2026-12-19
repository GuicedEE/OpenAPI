// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.google.inject.Provider;
import com.guicedee.guicedservlets.openapi.services.IGuicedSwaggerConfiguration;
import io.swagger.v3.oas.integration.*;
import io.swagger.v3.oas.integration.api.OpenAPIConfiguration;
import io.swagger.v3.oas.integration.api.OpenApiConfigurationLoader;
import io.swagger.v3.oas.models.OpenAPI;
import org.apache.commons.lang3.tuple.Pair;

import java.io.IOException;
import java.util.*;

/**
 * Guice provider that initializes and exposes a singleton {@link OpenAPI} model.
 *
 * <p>The provider builds a {@link SwaggerConfiguration}, applies any
 * {@link IGuicedSwaggerConfiguration} SPI contributions, configures the scanner
 * and reader, and registers a named context. The resulting model is read once
 * during construction and reused for subsequent injections.</p>
 */
public class OpenAPIProvider implements Provider<OpenAPI> {
    /**
     * Current OpenAPI configuration, possibly updated by SPI contributors.
     */
    private final OpenAPIConfiguration configuration;
    /**
     * Cached OpenAPI model read from the configured context.
     */
    private final OpenAPI openAPI;

    private static final String CLASSPATH = "classpath";
    private static final String FILE = "file";
    private static final List<String> CONFIGURATION_FILENAMES = List.of(
            "openapi-configuration.yaml", "openapi-configuration.json", "openapi.yaml", "openapi.json");

    /**
     * Known configuration loaders keyed by scheme name.
     */
    private static final Map<String, OpenApiConfigurationLoader> LOADERS = Map.of(
            CLASSPATH, new ClasspathOpenApiConfigurationLoader(),
            FILE, new FileOpenApiConfigurationLoader());

    /**
     * Builds the default OpenAPI model and registers the context.
     *
     * <p>Constructs a {@link GenericOpenApiContext} with the id {@code context},
     * assigns a {@link GuicedOpenApiScanner}, and reads the OpenAPI model once.</p>
     *
     * @throws IllegalStateException if the OpenAPI context cannot initialize
     */
    public OpenAPIProvider() {
        OpenAPIConfiguration configured = loadDefaultConfiguration();
        ServiceLoader<IGuicedSwaggerConfiguration> load = ServiceLoader.load(IGuicedSwaggerConfiguration.class);
        for (IGuicedSwaggerConfiguration conf : load) {
            configured = Objects.requireNonNull(
                    conf.config(configured),
                    "OpenAPI configuration SPI returned null: "
                            + conf.getClass().getName());
        }
        configuration = configured;
        GuicedOpenApiContext cc = new GuicedOpenApiContext(configuration);
        cc.setId("context");
        GuicedOpenApiScanner scanner = new GuicedOpenApiScanner();
        scanner.setConfiguration(configuration);
        cc.setOpenApiScanner(scanner);

        try {
            cc.init();
        } catch (OpenApiConfigurationException e) {
            throw new IllegalStateException("Cannot initialize the OpenAPI context", e);
        }
        openAPI = cc.read();
    }

    private static OpenAPIConfiguration loadDefaultConfiguration() {
        SwaggerConfiguration defaults = new SwaggerConfiguration().openAPI31(true);
        var match = findDefaultConfiguration();
        if (match.isPresent()) {
            var location = match.get();
            OpenApiConfigurationLoader loader = LOADERS.get(location.getLeft());
            try {
                OpenAPIConfiguration loaded = loader.load(location.getRight());
                if (!(loaded instanceof SwaggerConfiguration swagger)) {
                    throw new IllegalStateException("Invalid OpenAPI configuration: " + location);
                }
                defaults = swagger;
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read OpenAPI configuration: " + location, e);
            }
        }
        if (defaults.isReadAllResources() == null) defaults.setReadAllResources(true);
        if (defaults.isOpenAPI31() == null) defaults.setOpenAPI31(true);
        if (defaults.isConvertToOpenAPI31() == null) defaults.setConvertToOpenAPI31(false);
        if (defaults.isAlwaysResolveAppPath() == null) defaults.setAlwaysResolveAppPath(true);
        if (defaults.isPrettyPrint() == null) defaults.setPrettyPrint(true);
        return defaults;
    }

    private static Optional<Pair<String, String>> findDefaultConfiguration() {
        return List.of(CLASSPATH, FILE).stream()
                .flatMap(scheme -> CONFIGURATION_FILENAMES.stream()
                        .filter(filename -> LOADERS.get(scheme).exists(filename))
                        .map(filename -> Pair.of(scheme, filename)))
                .findFirst();
    }

    /**
     * Locates the first OpenAPI configuration file from the known defaults.
     *
     * @return an optional file name when a default configuration exists
     */
    public static Optional<String> locateDefaultConfiguration() {
        return findDefaultConfiguration().map(Pair::getValue);
    }

    /**
     * Returns the cached OpenAPI model produced at startup.
     *
     * @return the OpenAPI instance for this application
     */
    @Override
    public OpenAPI get() {
        return openAPI;
    }
}
