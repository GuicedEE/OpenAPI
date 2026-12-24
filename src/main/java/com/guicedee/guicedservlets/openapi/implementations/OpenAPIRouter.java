// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import io.swagger.v3.oas.integration.OpenApiContextLocator;
import io.swagger.v3.oas.integration.api.OpenApiContext;
import io.swagger.v3.oas.models.OpenAPI;
import io.vertx.ext.web.Router;

/**
 * Vertx router configurator that exposes OpenAPI documents for the application.
 *
 * <p>Registers {@code /openapi.json}, {@code /openapi.yaml} and the MicroProfile {@code /openapi} endpoints that
 * serialize the cached {@link OpenAPI} model using the OpenAPI context mappers.</p>
 */
public class OpenAPIRouter implements VertxRouterConfigurator<OpenAPIRouter> {
    @Override
    public Integer sortOrder() {
        return Integer.MIN_VALUE + 80;
    }

    /**
     * Adds the OpenAPI JSON and YAML routes to the provided router.
     *
     * @param builder the router instance to configure
     * @return the same router instance for chaining
     */
    @Override
    public Router builder(Router builder) {
        OpenApiContext openApiContext = OpenApiContextLocator.getInstance().getOpenApiContext("context");

        builder.get("/openapi.json")
                // Advertise the standard IANA media type for OpenAPI JSON.
                // Also accept the legacy "text/json" so either Accept header negotiates successfully.
                .produces("application/json")
                .produces("text/json")
                .enable()
                .handler(context -> {
                    var openAPI = IGuiceContext.get(OpenAPI.class);
                    String output = openApiContext.getOutputJsonMapper()
                            .writerWithDefaultPrettyPrinter()
                            .writeValueAsString(openAPI);
                    context.response()
                            .putHeader("Content-Type", "application/json")
                            .setStatusCode(200)
                            .end(output);
                });

        builder.get("/openapi.yaml").produces("application/yaml").enable().handler(context -> {
            var openAPI = IGuiceContext.get(OpenAPI.class);
            String output = openApiContext.getOutputYamlMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(openAPI);
            context.response().setStatusCode(200).end(output);
        });

        // MicroProfile OpenAPI: /openapi serves YAML unless the client asks for JSON.
        builder.get("/openapi").handler(context -> {
            var accept = context.request().getHeader("Accept");
            var openAPI = IGuiceContext.get(OpenAPI.class);
            if (accept != null && accept.toLowerCase().contains("json")) {
                context.response()
                        .putHeader("Content-Type", "application/json")
                        .setStatusCode(200)
                        .end(openApiContext.getOutputJsonMapper().writerWithDefaultPrettyPrinter().writeValueAsString(openAPI));
            } else {
                context.response()
                        .putHeader("Content-Type", "application/yaml")
                        .setStatusCode(200)
                        .end(openApiContext.getOutputYamlMapper().writerWithDefaultPrettyPrinter().writeValueAsString(openAPI));
            }
        });

        return builder;
    }
}
