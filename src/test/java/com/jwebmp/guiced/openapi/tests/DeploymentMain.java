// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import com.guicedee.client.IGuiceContext;

import java.util.concurrent.TimeUnit;

/**
 * Runs one fixture deployment in its own JVM: {@code DeploymentMain <alpha|beta> <swagger|microprofile> <port>}.
 * Prints {@code READY} once the lifecycle has finished loading and serves until its standard input is closed.
 */
public final class DeploymentMain {
    private DeploymentMain() {
    }

    public static void main(String[] args) throws Exception {
        String deployment = args[0];
        System.setProperty("guicedee.openapi.model", args[1]);
        System.setProperty("HTTP_PORT", args[2]);
        System.setProperty("HTTP_HOST", "127.0.0.1");
        System.setProperty("HTTP_ENABLED", "true");
        System.setProperty("HTTPS_ENABLED", "false");
        System.setProperty("GUICEDEE_DISCOVERY_MODE", "spi");
        DeploymentFixtures.install(deployment);
        IGuiceContext.registerModule(DeploymentMain.class);
        var context = IGuiceContext.instance();
        context.inject();
        context.getLoadingFinished().toCompletionStage().toCompletableFuture().get(30, TimeUnit.SECONDS);
        System.out.println("READY " + deployment);
        System.out.flush();
        while (System.in.read() >= 0) {
            // serve until the parent closes the pipe
        }
        context.destroy();
        System.exit(0);
    }
}
