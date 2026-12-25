// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import com.guicedee.client.services.IGuiceDiscovery;
import jakarta.ws.rs.ApplicationPath;

import java.util.Collection;
import java.util.List;

public final class ScannerDiscovery implements IGuiceDiscovery<ScannerDiscovery> {
    @Override
    public Collection<Class<?>> classes() {
        return List.of(ProviderResource.class, ApplicationResource.class, ScannerDiscovery.class,
                MicroProfileApplication.class);
    }

    @ApplicationPath("/")
    public static class ApplicationResource {
    }
}
