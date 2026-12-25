// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;

/** Carries the MicroProfile OpenAPI metadata, so the MicroProfile model is distinguishable from the Swagger one. */
@OpenAPIDefinition(info = @Info(title = MicroProfileApplication.TITLE, version = "9.9"))
public class MicroProfileApplication extends Application {
    public static final String TITLE = "MicroProfile Model";
}
