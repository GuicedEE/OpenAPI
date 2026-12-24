// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import com.guicedee.client.IGuiceContext;
import com.guicedee.guicedservlets.openapi.implementations.GuicedOpenApiScanner;
import com.guicedee.guicedservlets.openapi.implementations.OpenAPIRouter;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public class RestEasyModuleTest {

    @Test
    public void configureServlets() throws Exception {

        System.out.println("Starting...");
        IGuiceContext.registerModule(RestEasyModuleTest.class);
        var guiceContext = IGuiceContext.instance();
        guiceContext.inject();
        guiceContext.getLoadingFinished().toCompletionStage().toCompletableFuture().get(15, TimeUnit.SECONDS);
        assertConfiguredPackageDiscovery();
        assertEquals(Integer.MIN_VALUE + 80, new OpenAPIRouter().sortOrder());

        // Do stuff
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.of(5, ChronoUnit.SECONDS))
                .build();
        HttpResponse response = client.send(
                HttpRequest.newBuilder()
                        .GET()
                        .uri(new URI("http://localhost:8080/openapi.json"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        System.out.println("Response from openapi.json - " + response);
        System.out.println("Response from openapi.json - " + response.body());

        assertEquals(200, response.statusCode(), "Hello World Rest not available");
        String resp = response.body().toString();
        OpenAPI jsonSpec = Json31.mapper().readValue(resp, OpenAPI.class);

        if (!resp.contains("\"openapi\" :")) {
            fail("Open API Swagger not available");
        }

        response = client.send(
                HttpRequest.newBuilder()
                        .GET()
                        .uri(new URI("http://localhost:8080/openapi.yaml"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        System.out.println("Response from openapi.yaml - " + response);
        System.out.println("Response from openapi.yaml - " + response.body());
        assertEquals(200, response.statusCode(), "OpenAPI YAML endpoint not available");
        OpenAPI yamlSpec = Yaml31.mapper().readValue(response.body().toString(), OpenAPI.class);
        assertEquals(jsonSpec.getOpenapi(), yamlSpec.getOpenapi());
        assertEquals(Json31.mapper().valueToTree(jsonSpec), Json31.mapper().valueToTree(yamlSpec));

        // MicroProfile OpenAPI endpoint: the document generated from the MicroProfile annotations, YAML by default
        // and JSON when the client asks for it.
        var mpDefault = client.send(HttpRequest.newBuilder(URI.create("http://localhost:8080/openapi"))
                .timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, mpDefault.statusCode(), "/openapi default");
        assertEquals("application/yaml", mpDefault.headers().firstValue("Content-Type").orElseThrow());
        assertTrue(mpDefault.body().contains("openapi: 3."), mpDefault.body());
        var mpJson = client.send(HttpRequest.newBuilder(URI.create("http://localhost:8080/openapi"))
                .header("Accept", "application/json").timeout(Duration.ofSeconds(5)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, mpJson.statusCode(), "/openapi json");
        assertEquals("application/json", mpJson.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(Yaml31.mapper().readTree(mpDefault.body()), Json31.mapper().readTree(mpJson.body()));
        var mpFormat = client.send(HttpRequest.newBuilder(URI.create("http://localhost:8080/openapi?format=JSON"))
                .timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals("application/json", mpFormat.headers().firstValue("Content-Type").orElseThrow());

        var jsonRoute = URI.create("http://localhost:8080/openapi.json");
        for (String accept : new String[] {"application/json", "text/json"}) {
            var request = HttpRequest.newBuilder(jsonRoute).header("Accept", accept)
                    .timeout(Duration.ofSeconds(5)).build();
            var json = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, json.statusCode(), accept);
            assertEquals("application/json", json.headers().firstValue("Content-Type").orElseThrow());
            assertEquals(Json31.mapper().valueToTree(jsonSpec), Json31.mapper().readTree(json.body()));
        }
        var unsupported = HttpRequest.newBuilder(jsonRoute).header("Accept", "application/xml")
                .timeout(Duration.ofSeconds(5)).build();
        assertEquals(406, client.send(unsupported, HttpResponse.BodyHandlers.discarding()).statusCode());

        OpenAPI model = IGuiceContext.get(OpenAPI.class);
        var previousExtensions = model.getExtensions();
        model.setExtensions(Map.of("x-broken", new BrokenExtension()));
        try {
            for (String path : new String[] {"/openapi.json", "/openapi.yaml"}) {
                var request = HttpRequest.newBuilder(URI.create("http://localhost:8080" + path))
                        .timeout(Duration.ofSeconds(5))
                        .build();
                assertEquals(500, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode(), path);
            }
        } finally {
            model.setExtensions(previousExtensions);
        }
    }

    private static void assertConfiguredPackageDiscovery() {
        var scanner = new GuicedOpenApiScanner();
        var configuration = new SwaggerConfiguration();
        String prefix = "com.jwebmp.guiced.openapi";
        configuration.setResourcePackages(Set.of(prefix));
        scanner.setConfiguration(configuration);

        Set<Class<?>> resources = scanner.classes();

        assertTrue(resources.contains(ProviderResource.class));
        assertTrue(resources.stream().allMatch(resource -> resource.getPackageName().startsWith(prefix)));
    }

    public static class BrokenExtension {
        public String getValue() {
            throw new IllegalStateException("Cannot serialize this extension");
        }
    }

    public static void main(String[] args) throws Exception {
        new RestEasyModuleTest().configureServlets();
    }
}
