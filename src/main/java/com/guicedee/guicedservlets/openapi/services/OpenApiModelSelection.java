// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.services;

import com.guicedee.client.Environment;

import java.util.Locale;

/**
 * Chooses which OpenAPI model the module serves. Exactly one model is served at a time: the Swagger-annotation model
 * and the MicroProfile OpenAPI model are never merged.
 *
 * <p>The rule, applied once when the routes are registered at startup:</p>
 * <ol>
 *   <li>The setting {@value #PROPERTY} (system property {@code guicedee.openapi.model} or environment variable
 *   {@code GUICEDEE_OPENAPI_MODEL}, also read from {@code .env} files) is {@code auto} when absent or empty.</li>
 *   <li>{@code swagger} selects the Swagger-annotation model, whether or not the MicroProfile module is present.</li>
 *   <li>{@code microprofile} selects the MicroProfile OpenAPI model. When {@code com.guicedee:microprofile-openapi}
 *   is not on the module path or class path the application fails to start with an {@link IllegalStateException},
 *   rather than silently serving the other model.</li>
 *   <li>{@code auto} selects the MicroProfile model when {@code com.guicedee:microprofile-openapi} is present
 *   (the type {@value #MICROPROFILE_MARKER} loads), and the Swagger-annotation model otherwise.</li>
 *   <li>Any other value fails with an {@link IllegalArgumentException} that names the accepted values.</li>
 * </ol>
 *
 * <p>The selected model backs {@code GET /openapi}, {@code GET /openapi.json} and {@code GET /openapi.yaml}.</p>
 */
public enum OpenApiModelSelection {
    /** The document generated from the MicroProfile OpenAPI annotations by {@code microprofile-openapi}. */
    MICROPROFILE,
    /** The model generated from the Swagger (OpenAPI 3) annotations. */
    SWAGGER;

    /** The system property and, in upper snake case, the environment variable that overrides the choice. */
    public static final String PROPERTY = "guicedee.openapi.model";

    /** A type that only loads when {@code com.guicedee:microprofile-openapi} is present. */
    public static final String MICROPROFILE_MARKER = "com.guicedee.microprofile.openapi.MicroProfileOpenApi";

    /**
     * Resolves the selection for the running application from the configuration and the module graph.
     *
     * @return the model to serve
     */
    public static OpenApiModelSelection current() {
        return resolve(Environment.getSystemPropertyOrEnvironment(PROPERTY), microProfilePresent());
    }

    /**
     * Applies the selection rule.
     *
     * @param setting             the configured value, or {@code null} when not configured
     * @param microProfilePresent whether {@code microprofile-openapi} is available
     * @return the model to serve
     * @throws IllegalArgumentException if the setting is not {@code auto}, {@code microprofile} or {@code swagger}
     * @throws IllegalStateException    if {@code microprofile} is requested and the module is not present
     */
    public static OpenApiModelSelection resolve(String setting, boolean microProfilePresent) {
        String value = setting == null ? "" : setting.strip().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "", "auto" -> microProfilePresent ? MICROPROFILE : SWAGGER;
            case "swagger" -> SWAGGER;
            case "microprofile" -> {
                if (!microProfilePresent) {
                    throw new IllegalStateException(PROPERTY + "=microprofile needs com.guicedee:microprofile-openapi on the"
                            + " module path or class path, and it is not present");
                }
                yield MICROPROFILE;
            }
            default -> throw new IllegalArgumentException(PROPERTY + " must be auto, microprofile or swagger, not '"
                    + setting + "'");
        };
    }

    /**
     * Whether {@code com.guicedee:microprofile-openapi} is available to this module.
     *
     * @return {@code true} when its public entry point loads
     */
    public static boolean microProfilePresent() {
        try {
            Class.forName(MICROPROFILE_MARKER, false, OpenApiModelSelection.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
