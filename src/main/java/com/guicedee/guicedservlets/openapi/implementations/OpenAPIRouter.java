// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.guicedee.client.IGuiceContext;
import com.guicedee.guicedservlets.openapi.services.OpenApiModelSelection;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import io.swagger.v3.oas.integration.OpenApiContextLocator;
import io.swagger.v3.oas.integration.api.OpenApiContext;
import io.swagger.v3.oas.models.OpenAPI;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.Supplier;

/**
 * Vertx router configurator that exposes the OpenAPI document of the application.
 *
 * <p>Exactly one model is served, chosen by {@link OpenApiModelSelection}: the document generated from the MicroProfile
 * OpenAPI annotations by {@code com.guicedee.microprofile.openapi}, or the Swagger-annotation {@link OpenAPI} model.
 * The two are never merged. The selected model backs all three routes: {@code /openapi.json} (JSON), {@code /openapi.yaml}
 * (YAML) and {@code /openapi}, which answers YAML by default and JSON when the {@code Accept} header names JSON or
 * {@code ?format=JSON} is given.</p>
 */
public class OpenAPIRouter implements VertxRouterConfigurator<OpenAPIRouter> {
    private static final Logger log = LogManager.getLogger(OpenAPIRouter.class);

    @Override
    public Integer sortOrder() {
        return Integer.MIN_VALUE + 80;
    }

    /**
     * Adds the OpenAPI routes to the provided router, backed by the selected model.
     *
     * @param builder the router instance to configure
     * @return the same router instance for chaining
     * @see OpenApiModelSelection
     */
    @Override
    public Router builder(Router builder) {
        OpenApiModelSelection selection = OpenApiModelSelection.current();
        log.info("OpenAPI documents are served from the {} model", selection);

        Supplier<String> json;
        Supplier<String> yaml;
        if (selection == OpenApiModelSelection.MICROPROFILE) {
            json = MicroProfileDocument::json;
            yaml = MicroProfileDocument::yaml;
        } else {
            OpenApiContext openApiContext = OpenApiContextLocator.getInstance().getOpenApiContext("context");
            json = () -> openApiContext.getOutputJsonMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(IGuiceContext.get(OpenAPI.class));
            yaml = () -> openApiContext.getOutputYamlMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(IGuiceContext.get(OpenAPI.class));
        }

        builder.get("/openapi.json")
                // Advertise the standard IANA media type for OpenAPI JSON.
                // Also accept the legacy "text/json" so either Accept header negotiates successfully.
                .produces("application/json")
                .produces("text/json")
                .enable()
                .handler(context -> context.response()
                        .putHeader("Content-Type", "application/json")
                        .setStatusCode(200)
                        .end(json.get()));

        builder.get("/openapi.yaml")
                .produces("application/yaml")
                .enable()
                .handler(context -> context.response().setStatusCode(200).end(yaml.get()));

        // /openapi: YAML unless the client asks for JSON through the Accept header or the format parameter.
        builder.get("/openapi").handler(context -> {
            if (wantsJson(context)) {
                context.response()
                        .putHeader("Content-Type", "application/json")
                        .setStatusCode(200)
                        .end(json.get());
            } else {
                context.response()
                        .putHeader("Content-Type", "application/yaml")
                        .setStatusCode(200)
                        .end(yaml.get());
            }
        });

        return builder;
    }

    private static boolean wantsJson(RoutingContext context) {
        var accept = context.request().getHeader("Accept");
        var format = context.request().getParam("format");
        return format != null ? "JSON".equalsIgnoreCase(format)
                : accept != null && accept.toLowerCase().contains("json");
    }
}
