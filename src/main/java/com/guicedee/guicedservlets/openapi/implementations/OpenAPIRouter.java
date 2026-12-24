// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.microprofile.openapi.MicroProfileOpenApi;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import io.swagger.v3.oas.integration.OpenApiContextLocator;
import io.swagger.v3.oas.integration.api.OpenApiContext;
import io.swagger.v3.oas.models.OpenAPI;
import io.vertx.ext.web.Router;

/**
 * Vertx router configurator that exposes OpenAPI documents for the application.
 *
 * <p>Registers {@code /openapi.json} and {@code /openapi.yaml}, which serialize the cached Swagger {@link OpenAPI} model,
 * and the MicroProfile {@code /openapi} endpoint, which serves the document that {@code com.guicedee.microprofile.openapi}
 * generates from the MicroProfile OpenAPI annotations.</p>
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

        // MicroProfile OpenAPI: /openapi serves the model generated from the MicroProfile OpenAPI annotations, as YAML
        // unless the client asks for JSON through the Accept header or the format parameter.
        builder.get("/openapi").handler(context -> {
            var accept = context.request().getHeader("Accept");
            var format = context.request().getParam("format");
            boolean json = format != null ? "JSON".equalsIgnoreCase(format)
                    : accept != null && accept.toLowerCase().contains("json");
            if (json) {
                context.response()
                        .putHeader("Content-Type", "application/json")
                        .setStatusCode(200)
                        .end(MicroProfileOpenApi.json());
            } else {
                context.response()
                        .putHeader("Content-Type", "application/yaml")
                        .setStatusCode(200)
                        .end(MicroProfileOpenApi.yaml());
            }
        });

        return builder;
    }
}
