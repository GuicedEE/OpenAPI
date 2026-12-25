// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import java.util.List;
import java.util.Set;

/**
 * The two fixture deployments, "alpha" and "beta". Each owns one resource, one schema and one application definition
 * (with its title); installing one makes the next Guiced lifecycle discover only that set, for the MicroProfile model
 * through {@link ScannerDiscovery}, and for the Swagger model through {@link ProviderConfiguration}.
 */
public final class DeploymentFixtures {
    private DeploymentFixtures() {
    }

    public static String title(String deployment) {
        return switch (deployment) {
            case "alpha" -> AlphaResource.TITLE;
            case "beta" -> BetaResource.TITLE;
            default -> throw new IllegalArgumentException(deployment);
        };
    }

    public static Class<?> resource(String deployment) {
        return switch (deployment) {
            case "alpha" -> AlphaResource.class;
            case "beta" -> BetaResource.class;
            default -> throw new IllegalArgumentException(deployment);
        };
    }

    public static void install(String deployment) {
        Class<?> resource = resource(deployment);
        Class<?> application = deployment.equals("alpha") ? AlphaResource.AlphaApplication.class
                : BetaResource.BetaApplication.class;
        ScannerDiscovery.deployment = () -> List.of(ScannerDiscovery.ApplicationResource.class, ScannerDiscovery.class,
                resource, application);
        ProviderConfiguration.contribution = configuration -> {
            var swagger = (SwaggerConfiguration) configuration;
            swagger.setResourceClasses(Set.of(resource.getName()));
            swagger.setOpenAPI(new OpenAPI().info(new Info().title(title(deployment)).version("1")));
            return swagger;
        };
    }

    public static void reset() {
        ScannerDiscovery.deployment = ScannerDiscovery.DEFAULT;
        ProviderConfiguration.contribution = java.util.function.UnaryOperator.identity();
    }
}
