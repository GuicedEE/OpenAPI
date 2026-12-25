// SPDX-License-Identifier: Apache-2.0
import com.guicedee.client.services.lifecycle.IGuiceModule;
import com.guicedee.client.services.IGuiceDiscovery;
import com.jwebmp.guiced.openapi.tests.RestTestBinding;
import com.jwebmp.guiced.openapi.tests.ScannerDiscovery;

module guiced.openapi.tests {
    requires com.guicedee.openapi;
    requires com.guicedee.microprofile.openapi;
    requires org.eclipse.microprofile.openapi;
    requires java.net.http;
    requires org.junit.jupiter.api;
    // requires org.slf4j;
    // requires org.slf4j.simple;
    requires jakarta.ws.rs;
    requires com.guicedee.modules.services.openapi;
    requires com.google.guice;
    requires com.guicedee.client;
    requires io.smallrye.mutiny;
    requires io.vertx.core;
    requires io.vertx.web.client;
    requires tools.jackson.databind;
    requires tools.jackson.dataformat.yaml;

    provides IGuiceModule with
            RestTestBinding;
    provides IGuiceDiscovery with
            ScannerDiscovery;
    provides com.guicedee.guicedservlets.openapi.services.IGuicedSwaggerConfiguration with
            com.jwebmp.guiced.openapi.tests.ProviderConfiguration;

    exports com.jwebmp.guiced.openapi.tests to
            com.guicedee.modules.services.openapi;

    opens com.guicedee.guicedservlets.openapi.implementations.test to
            org.junit.platform.commons,
            tools.jackson.databind,
            com.google.guice;
    opens com.jwebmp.guiced.openapi.tests to
            org.junit.platform.commons,
            tools.jackson.databind,
            com.google.guice,
            com.zandero.rest.vertx;
}
