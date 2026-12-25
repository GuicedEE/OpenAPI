// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.client.IGuiceContext;
import com.jwebmp.guiced.openapi.tests.ProviderConfiguration;
import com.jwebmp.guiced.openapi.tests.ProviderResource;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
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

import static org.junit.jupiter.api.Assertions.*;

/**
 * Owner-level evidence for GuicedEE/GuicedVertxWeb#4 (OpenAPI): configuration A publishes its model at
 * {@code /openapi.json}; destroy releases the listener; configuration B, started with different SPI configuration on
 * another port, must publish its own model and nothing of A's metadata.
 */
class OpenApiResetTest {
    private static final String HOST = "127.0.0.1";

    private static int freePort() throws Exception {
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName(HOST))) {
            return socket.getLocalPort();
        }
    }

    private static UnaryOperator<io.swagger.v3.oas.integration.api.OpenAPIConfiguration> titled(String title) {
        return configuration -> {
            var swagger = (SwaggerConfiguration) configuration;
            swagger.setResourceClasses(Set.of(ProviderResource.class.getName()));
            swagger.setOpenAPI(new OpenAPI().info(new Info().title(title).version("1")));
            return swagger;
        };
    }

    private static void start(int port) throws Exception {
        System.setProperty("HTTP_PORT", Integer.toString(port));
        IGuiceContext.registerModule(OpenApiResetTest.class);
        var context = IGuiceContext.instance();
        context.inject();
        context.getLoadingFinished().toCompletionStage().toCompletableFuture().get(15, TimeUnit.SECONDS);
    }

    private static HttpResponse<String> get(HttpClient client, int port, String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://" + HOST + ":" + port + path))
                        .timeout(Duration.ofSeconds(10))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void publishedModelAndListenerDoNotSurviveDestroy() throws Exception {
        Map<String, String> previous = new HashMap<>();
        for (String key : new String[] {"HTTP_HOST", "HTTP_PORT", "HTTP_ENABLED", "HTTPS_ENABLED", "GUICEDEE_DISCOVERY_MODE",
                "guicedee.openapi.model"})
            previous.put(key, System.getProperty(key));
        System.setProperty("GUICEDEE_DISCOVERY_MODE", "spi");
        // The Swagger model is under test; microprofile-openapi is on the test module path and would be auto-selected.
        System.setProperty("guicedee.openapi.model", "swagger");
        System.setProperty("HTTP_HOST", HOST);
        System.setProperty("HTTP_ENABLED", "true");
        System.setProperty("HTTPS_ENABLED", "false");
        int portA = freePort();
        int portB;
        do {
            portB = freePort();
        } while (portB == portA);
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            ProviderConfiguration.contribution = titled("Generation A");
            start(portA);
            var a = get(client, portA, "/openapi.json");
            assertEquals(200, a.statusCode(), a.body());
            assertTrue(a.body().contains("Generation A"), a.body());
            var yamlA = get(client, portA, "/openapi.yaml");
            assertEquals(200, yamlA.statusCode());
            assertTrue(yamlA.body().contains("Generation A"));

            IGuiceContext.instance().destroy();
            try (var closed = new Socket()) {
                assertThrows(ConnectException.class, () -> closed.connect(new InetSocketAddress(HOST, portA), 3000));
            }

            ProviderConfiguration.contribution = titled("Generation B");
            start(portB);
            var b = get(client, portB, "/openapi.json");
            assertEquals(200, b.statusCode(), b.body());
            assertTrue(b.body().contains("Generation B"), b.body());
            assertFalse(b.body().contains("Generation A"), "A's metadata survived into B");
            var yamlB = get(client, portB, "/openapi.yaml");
            assertTrue(yamlB.body().contains("Generation B"));
            assertFalse(yamlB.body().contains("Generation A"));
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
