// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.client.IGuiceContext;
import com.jwebmp.guiced.openapi.tests.ProviderConfiguration;
import com.jwebmp.guiced.openapi.tests.ProviderResource;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Golden responses of the three document routes, one set per selected model. For each of {@code swagger} and
 * {@code microprofile} the test starts a Guiced lifecycle, reads {@code /openapi}, {@code /openapi.json} and
 * {@code /openapi.yaml} over real HTTP, normalizes the bodies and compares them to the files under
 * {@code src/test/resources/golden/<model>/}.
 *
 * <p>Normalization: the body is parsed (JSON or YAML) and rewritten with every map sorted by key, two-space indent and
 * {@code \n} line endings, so key order and whitespace never matter. The documents carry no volatile field (no
 * timestamp, port or host) so nothing is removed; the test asserts that the port the deployment listened on does not
 * appear anywhere in the bodies. Regenerate the files with {@code -Dgolden.update=true} and review the diff.
 */
class OpenApiGoldenResponsesTest {
    private static final String HOST = "127.0.0.1";
    private static final Path GOLDEN = Path.of("src", "test", "resources", "golden");
    private static final boolean UPDATE = Boolean.getBoolean("golden.update");

    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();
    private static final YAMLMapper YAML = YAMLMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    private static int freePort() throws Exception {
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName(HOST))) {
            return socket.getLocalPort();
        }
    }

    private static void start(int port, String selection) throws Exception {
        System.setProperty("HTTP_PORT", Integer.toString(port));
        System.setProperty("guicedee.openapi.model", selection);
        IGuiceContext.registerModule(OpenApiGoldenResponsesTest.class);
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

    /** Parses a JSON or YAML body and writes it back as sorted, indented JSON with {@code \n} line endings. */
    static String normalizedJson(String body, boolean yaml) {
        Object tree = (yaml ? YAML : JSON).readValue(body, Object.class);
        return JSON.writeValueAsString(tree).replace("\r\n", "\n") + "\n";
    }

    /** Parses a JSON or YAML body and writes it back as sorted YAML with {@code \n} line endings. */
    static String normalizedYaml(String body, boolean yaml) {
        Object tree = (yaml ? YAML : JSON).readValue(body, Object.class);
        return YAML.writeValueAsString(tree).replace("\r\n", "\n");
    }

    private static void assertGolden(Path file, String actual) throws Exception {
        if (UPDATE) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, actual, StandardCharsets.UTF_8);
            return;
        }
        assertTrue(Files.exists(file), "missing golden file " + file + ", generate it with -Dgolden.update=true");
        assertEquals(Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n"), actual, file.toString());
    }

    private static void assertGoldenRoutes(HttpClient client, String model) throws Exception {
        int port = freePort();
        start(port, model);
        try {
            var json = get(client, port, "/openapi.json", null);
            var yaml = get(client, port, "/openapi.yaml", null);
            var defaultRoute = get(client, port, "/openapi", null);
            var jsonByAccept = get(client, port, "/openapi", "application/json");
            var jsonByFormat = get(client, port, "/openapi?format=JSON", null);
            for (var response : new HttpResponse<?>[] {json, yaml, defaultRoute, jsonByAccept, jsonByFormat}) {
                assertEquals(200, response.statusCode(), model + " " + response.uri() + " " + response.body());
                assertTrue(!String.valueOf(response.body()).contains(Integer.toString(port)),
                        model + " " + response.uri() + " carries the volatile port");
            }

            String expectedJson = normalizedJson(json.body(), false);
            String expectedYaml = normalizedYaml(json.body(), false);
            // Every route that serves YAML or JSON serves the same document.
            assertEquals(expectedJson, normalizedJson(yaml.body(), true), model + " /openapi.yaml differs from /openapi.json");
            assertEquals(expectedJson, normalizedJson(defaultRoute.body(), true), model + " /openapi differs");
            assertEquals(expectedJson, normalizedJson(jsonByAccept.body(), false), model + " /openapi Accept differs");
            assertEquals(expectedJson, normalizedJson(jsonByFormat.body(), false), model + " /openapi?format differs");

            assertGolden(GOLDEN.resolve(model).resolve("openapi.json"), expectedJson);
            assertGolden(GOLDEN.resolve(model).resolve("openapi.yaml"), normalizedYaml(yaml.body(), true));
            assertEquals(expectedYaml, normalizedYaml(yaml.body(), true), model + " YAML normal form differs");
        } finally {
            IGuiceContext.instance().destroy();
        }
    }

    @Test
    void goldenResponsesPerSelectedModel() throws Exception {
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
            swagger.setOpenAPI(new OpenAPI().info(new Info().title("Swagger Model").version("1")));
            return swagger;
        };
        // Earlier tests in this JVM may have left a lifecycle running; each model must start fresh.
        IGuiceContext.instance().destroy();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            assertGoldenRoutes(client, "swagger");
            assertGoldenRoutes(client, "microprofile");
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
