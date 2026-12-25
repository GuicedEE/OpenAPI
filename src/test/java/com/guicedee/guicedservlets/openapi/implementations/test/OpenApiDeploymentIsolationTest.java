// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.client.IGuiceContext;
import com.jwebmp.guiced.openapi.tests.DeploymentFixtures;
import com.jwebmp.guiced.openapi.tests.DeploymentMain;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A second deployment cannot see the first deployment's resources or models. Two fixture deployments each own one
 * resource path, one schema and one application title. The deployments are compared
 * <ul>
 *   <li>concurrently, in two separate JVMs started from the test module path (a Guiced lifecycle is one per JVM, so
 *   this is the only way to have both serving at once), for the MicroProfile and the Swagger model, and</li>
 *   <li>one after the other inside this JVM, for the MicroProfile model, where the second lifecycle starts after the
 *   first one was destroyed.</li>
 * </ul>
 */
class OpenApiDeploymentIsolationTest {
    private static final String HOST = "127.0.0.1";

    private static int freePort() throws Exception {
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName(HOST))) {
            return socket.getLocalPort();
        }
    }

    private static HttpResponse<String> get(HttpClient client, int port, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://" + HOST + ":" + port + path))
                .timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Every route serves exactly the document of {@code own}, and nothing at all of {@code other}. */
    private static void assertOnlyOwn(HttpClient client, int port, String own, String other, String context)
            throws Exception {
        for (String route : new String[] {"/openapi.json", "/openapi.yaml", "/openapi"}) {
            var response = get(client, port, route);
            String body = response.body();
            assertEquals(200, response.statusCode(), context + " " + route + " " + body);
            assertTrue(body.contains(DeploymentFixtures.title(own)), context + " " + route + " lacks its own title: " + body);
            assertTrue(body.contains(pathOf(own)), context + " " + route + " lacks its own resource: " + body);
            assertFalse(body.contains(DeploymentFixtures.title(other)), context + " " + route + " shows the other title: " + body);
            assertFalse(body.contains(pathOf(other)), context + " " + route + " shows the other resource: " + body);
            assertFalse(body.contains(modelOf(other)), context + " " + route + " shows the other model: " + body);
        }
    }

    private static String pathOf(String deployment) {
        return deployment.equals("alpha") ? "/alpha-resource" : "/beta-resource";
    }

    private static String modelOf(String deployment) {
        return deployment.equals("alpha") ? "AlphaModel" : "BetaModel";
    }

    private record Child(String deployment, int port, Process process) implements AutoCloseable {
        @Override
        public void close() throws Exception {
            process.getOutputStream().close();
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(10, TimeUnit.SECONDS);
            }
        }
    }

    /** Starts one deployment in a JVM of its own, on the same module path as this test, and waits for it to serve. */
    private static Child startChild(String deployment, String model, List<String> log) throws Exception {
        int port = freePort();
        String java = ProcessHandle.current().info().command().orElseThrow();
        String modulePath = System.getProperty("jdk.module.path");
        assertTrue(modulePath != null && !modulePath.isBlank(), "the test must run on the module path");
        var process = new ProcessBuilder(java, "-p", modulePath,
                "-m", "guiced.openapi.tests/" + DeploymentMain.class.getName(), deployment, model, Integer.toString(port))
                .redirectErrorStream(true).start();
        var ready = new CompletableFuture<Void>();
        Thread.ofVirtual().start(() -> {
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (log) {
                        log.add(deployment + ": " + line);
                    }
                    if (line.startsWith("READY ")) ready.complete(null);
                }
            } catch (Exception e) {
                ready.completeExceptionally(e);
            } finally {
                ready.completeExceptionally(new IllegalStateException(deployment + " JVM ended before READY"));
            }
        });
        try {
            ready.get(60, TimeUnit.SECONDS);
        } catch (Exception e) {
            process.destroyForcibly();
            synchronized (log) {
                throw new AssertionError(deployment + " did not start: " + String.join("\n", log), e);
            }
        }
        return new Child(deployment, port, process);
    }

    @Test
    void concurrentDeploymentsInSeparateJvmsOnlySeeTheirOwnResourcesAndModels() throws Exception {
        List<String> log = new ArrayList<>();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            for (String model : new String[] {"microprofile", "swagger"}) {
                try (var alpha = startChild("alpha", model, log); var beta = startChild("beta", model, log)) {
                    assertTrue(alpha.process().isAlive() && beta.process().isAlive(), "both deployments serve at once");
                    assertTrue(alpha.port() != beta.port());
                    assertTrue(alpha.process().pid() != beta.process().pid());
                    assertOnlyOwn(client, alpha.port(), "alpha", "beta", model + " alpha");
                    assertOnlyOwn(client, beta.port(), "beta", "alpha", model + " beta");
                    // The first deployment is unchanged after the second one has served.
                    assertOnlyOwn(client, alpha.port(), "alpha", "beta", model + " alpha again");
                }
            }
        }
    }

    @Test
    void aSecondLifecycleInTheSameJvmOnlySeesItsOwnResourcesAndModels() throws Exception {
        Map<String, String> previous = new HashMap<>();
        for (String key : new String[] {"HTTP_HOST", "HTTP_PORT", "HTTP_ENABLED", "HTTPS_ENABLED",
                "GUICEDEE_DISCOVERY_MODE", "guicedee.openapi.model"})
            previous.put(key, System.getProperty(key));
        System.setProperty("GUICEDEE_DISCOVERY_MODE", "spi");
        System.setProperty("guicedee.openapi.model", "microprofile");
        System.setProperty("HTTP_HOST", HOST);
        System.setProperty("HTTP_ENABLED", "true");
        System.setProperty("HTTPS_ENABLED", "false");
        // Earlier tests in this JVM may have left a lifecycle running; the first deployment must start fresh.
        IGuiceContext.instance().destroy();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            for (String[] pair : new String[][] {{"alpha", "beta"}, {"beta", "alpha"}}) {
                int port = freePort();
                DeploymentFixtures.install(pair[0]);
                System.setProperty("HTTP_PORT", Integer.toString(port));
                IGuiceContext.registerModule(OpenApiDeploymentIsolationTest.class);
                var context = IGuiceContext.instance();
                context.inject();
                context.getLoadingFinished().toCompletionStage().toCompletableFuture().get(15, TimeUnit.SECONDS);
                try {
                    assertOnlyOwn(client, port, pair[0], pair[1], "in-JVM " + pair[0] + " after " + pair[1]);
                } finally {
                    IGuiceContext.instance().destroy();
                }
            }
        } finally {
            DeploymentFixtures.reset();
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
