// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import com.guicedee.client.services.IGuiceDiscovery;
import jakarta.ws.rs.ApplicationPath;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

public final class ScannerDiscovery implements IGuiceDiscovery<ScannerDiscovery> {
    /**
     * The classes the next deployment discovers. Tests that stand a deployment up with its own resource set replace
     * this before starting the lifecycle and restore {@link #DEFAULT} afterwards.
     */
    public static final Supplier<Collection<Class<?>>> DEFAULT = () -> List.of(ProviderResource.class,
            ApplicationResource.class, ScannerDiscovery.class, MicroProfileApplication.class);

    public static volatile Supplier<Collection<Class<?>>> deployment = DEFAULT;

    @Override
    public Collection<Class<?>> classes() {
        return deployment.get();
    }

    @ApplicationPath("/")
    public static class ApplicationResource {
    }
}
