// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.client.IGuiceContext;
import com.jwebmp.guiced.openapi.tests.MicroProfileApplication;
import com.jwebmp.guiced.openapi.tests.ProviderConfiguration;
import com.jwebmp.guiced.openapi.tests.ProviderResource;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code /openapi}, {@code /openapi.json} and {@code /openapi.yaml} serve exactly one model, the selected one. Each
 * selection starts a fresh Guiced lifecycle on its own port with both a Swagger model titled "Swagger Model" and a
 * MicroProfile model titled "MicroProfile Model" available, and asserts that only the selected title is served.
 */
class OpenApiModelEndpointsTest {
    private static final String HOST = "127.0.0.1";
    private static final String SWAGGER_TITLE = "Swagger Model";
    private static final String MICROPROFILE_TITLE = MicroProfileApplication.TITLE;

    private static int freePort() throws Exception {
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName(HOST))) {
            return socket.getLocalPort();
        }
    }

    private static void start(int port, String selection) throws Exception {
        System.setProperty("HTTP_PORT", Integer.toString(port));
        if (selection == null) System.clearProperty("guicedee.openapi.model");
        else System.setProperty("guicedee.openapi.model", selection);
        IGuiceContext.registerModule(OpenApiModelEndpointsTest.class);
        var context = IGuiceContext.instance();
        context.inject();
        context.getLoadingFinished().toCompletionStage().toCompletableFuture().get(15, TimeUnit.SECONDS);
    }

    private static HttpResponse<String> get(HttpClient client, int port, String path, String accept) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://" + HOST + ":" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (accept != null) request.header("Accept", accept);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Starts a lifecycle with the selection and asserts that every route serves only {@code served}. */
    private static void assertServes(HttpClient client, String selection, String served, String notServed)
            throws Exception {
        int port = freePort();
        start(port, selection);
        try {
            var json = get(client, port, "/openapi.json", null);
            var yaml = get(client, port, "/openapi.yaml", null);
            var mpDefault = get(client, port, "/openapi", null);
            var mpJson = get(client, port, "/openapi", "application/json");
            var mpFormat = get(client, port, "/openapi?format=JSON", null);

            for (var response : new HttpResponse<?>[] {json, yaml, mpDefault, mpJson, mpFormat}) {
                assertEquals(200, response.statusCode(), response.uri() + " " + response.body());
                String body = String.valueOf(response.body());
                assertTrue(body.contains(served), selection + " " + response.uri() + " serves " + served + ": " + body);
                assertFalse(body.contains(notServed), selection + " " + response.uri() + " merged " + notServed);
            }
            assertEquals("application/json", json.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("application/yaml", mpDefault.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("application/json", mpJson.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("application/json", mpFormat.headers().firstValue("Content-Type").orElseThrow());
            assertTrue(yaml.body().contains("openapi: 3.") || yaml.body().contains("openapi: \"3."), yaml.body());
            assertEquals(406, get(client, port, "/openapi.json", "application/xml").statusCode());
        } finally {
            IGuiceContext.instance().destroy();
        }
    }

    @Test
    void exactlyOneModelIsServedPerSelection() throws Exception {
        Map<String, String> previous = new HashMap<>();
        for (String key : new String[] {"HTTP_HOST", "HTTP_PORT", "HTTP_ENABLED", "HTTPS_ENABLED",
                "GUICEDEE_DISCOVERY_MODE", "guicedee.openapi.model"})
            previous.put(key, System.getProperty(key));
        System.setProperty("GUICEDEE_DISCOVERY_MODE", "spi");
        System.setProperty("HTTP_HOST", HOST);
        System.setProperty("HTTP_ENABLED", "true");
        System.setProperty("HTTPS_ENABLED", "false");
        ProviderConfiguration.contribution = configuration -> {
            var swagger = (SwaggerConfiguration) configuration;
            swagger.setResourceClasses(Set.of(ProviderResource.class.getName()));
            swagger.setOpenAPI(new OpenAPI().info(new Info().title(SWAGGER_TITLE).version("1")));
            return swagger;
        };
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            // Explicit overrides, in both directions, with both modules present.
            assertServes(client, "swagger", SWAGGER_TITLE, MICROPROFILE_TITLE);
            assertServes(client, "microprofile", MICROPROFILE_TITLE, SWAGGER_TITLE);
            // Default: auto, and microprofile-openapi is present, so the MicroProfile model.
            assertServes(client, null, MICROPROFILE_TITLE, SWAGGER_TITLE);
            assertServes(client, "auto", MICROPROFILE_TITLE, SWAGGER_TITLE);
        } finally {
            ProviderConfiguration.contribution = UnaryOperator.identity();
            try {
                IGuiceContext.instance().destroy();
            } finally {
                previous.forEach((key, value) -> {
                    if (value == null) System.clearProperty(key);
                    else System.setProperty(key, value);
                });
            }
        }
    }
}
