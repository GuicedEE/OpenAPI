// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.guicedee.client.utils.Discovery;
import com.guicedee.client.utils.ClassLoading;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Webhooks;
import io.swagger.v3.oas.integration.IgnoredPackages;
import io.swagger.v3.oas.integration.api.OpenAPIConfiguration;
import io.swagger.v3.oas.integration.api.OpenApiScanner;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * OpenAPI scanner that uses registered discovery metadata and optional ClassGraph scanning to discover
 * resource and OpenAPI definition classes.
 *
 * <p>The scanner honors configuration-defined packages or classes and falls
 * back to discovery that excludes known ignored packages.</p>
 */
@Log4j2
public class GuicedOpenApiScanner implements OpenApiScanner {
    private static final String REST_PATH = "jakarta.ws.rs.Path";
    private static final String APPLICATION_PATH = "jakarta.ws.rs.ApplicationPath";

    /**
     * Packages that are excluded from scanning when all packages are allowed.
     */
    static final Set<String> ignored = new HashSet<>();

    static {
        ignored.addAll(IgnoredPackages.ignored);
        ignored.add("io.swagger.v3.rest");
        ignored.add("com.guicedee.guicedservlets.openapi.implementations");
    }

    /**
     * The OpenAPI configuration provided by the integration context.
     */
    OpenAPIConfiguration openApiConfiguration;

    /**
     * Sets the configuration that drives scanning behavior.
     *
     * @param openApiConfiguration the OpenAPI configuration from the context
     */
    @Override
    public void setConfiguration(OpenAPIConfiguration openApiConfiguration) {
        this.openApiConfiguration = openApiConfiguration;
    }

    /**
     * Resolves the set of resource classes to be used by the OpenAPI reader.
     *
     * <p>When {@code resourceClasses} are provided they are loaded directly.
     * When {@code resourcePackages} are provided, only matching packages are
     * included. Otherwise all scanned resources are included except ignored
     * packages.</p>
     *
     * @return the resolved set of OpenAPI resource classes
     */
    @Override
    public Set<Class<?>> classes() {
        Set<String> resourceClasses = openApiConfiguration.getResourceClasses();
        if (resourceClasses != null && !resourceClasses.isEmpty()) {
            return loadConfiguredClasses(resourceClasses);
        }

        Predicate<String> acceptsPackage = packageFilter(openApiConfiguration.getResourcePackages());
        return discoverClasses().stream()
                .filter(candidate -> acceptsPackage.test(candidate.getPackageName()))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private Set<Class<?>> loadConfiguredClasses(Set<String> resourceClasses) {
        Set<Class<?>> classes = new HashSet<>();
        for (String className : resourceClasses) {
            if (isIgnored(className)) {
                continue;
            }
            try {
                classes.add(Class.forName(className));
            } catch (ClassNotFoundException e) {
                log.warn("Could not load configured OpenAPI resource class {}", className, e);
            }
        }
        return classes;
    }

    private Predicate<String> packageFilter(Set<String> resourcePackages) {
        if (resourcePackages == null || resourcePackages.isEmpty()) {
            return packageName -> ignored.stream().noneMatch(packageName::startsWith);
        }

        var acceptablePackages = resourcePackages.stream().filter(pkg -> !isIgnored(pkg)).toList();
        return packageName -> acceptablePackages.stream().anyMatch(packageName::startsWith);
    }

    private Set<Class<?>> discoverClasses() {
        Set<Class<?>> classes = new HashSet<>(Discovery.annotatedClasses(OpenAPIDefinition.class));
        classes.addAll(Discovery.annotatedClasses(Webhooks.class));
        for (Class<?> registered : Discovery.registeredClasses()) {
            if (hasRestAnnotation(registered)) {
                classes.add(registered);
            }
        }
        if (!Discovery.isSpiOnly()) {
            var scan = Discovery.scanResult();
            classes.addAll(ClassLoading.loadClasses(scan.getClassesWithAnnotation(REST_PATH)));
            classes.addAll(ClassLoading.loadClasses(scan.getClassesWithAnnotation(APPLICATION_PATH)));
        }
        return classes;
    }

    private static boolean hasRestAnnotation(Class<?> candidate) {
        // Keep Jakarta REST optional by checking annotation names without linking its API.
        for (var annotation : candidate.getAnnotations()) {
            String name = annotation.annotationType().getName();
            if (REST_PATH.equals(name) || APPLICATION_PATH.equals(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the OpenAPI scanner resources map.
     *
     * @return an empty resource map; class scanning is used instead
     */
    @Override
    public Map<String, Object> resources() {
        return new HashMap<>();
    }

    /**
     * Determines whether the provided class or package should be excluded.
     *
     * @param classOrPackageName fully-qualified class or package name
     * @return {@code true} when the name is blank or in an ignored package
     */
    protected boolean isIgnored(String classOrPackageName) {
        if (StringUtils.isBlank(classOrPackageName)) {
            return true;
        }
        return ignored.stream().anyMatch(classOrPackageName::startsWith);
    }
}
