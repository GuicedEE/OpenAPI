// SPDX-License-Identifier: Apache-2.0
package com.jwebmp.guiced.openapi.tests;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;

/** Deployment "beta": a resource, a model type and an application definition that no other deployment may see. */
@Path("/beta-resource")
@Produces("application/json")
public class BetaResource {
    public static final String TITLE = "Beta Deployment";

    @GET
    @APIResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = BetaModel.class)))
    public BetaModel get() {
        throw new AssertionError("Spec generation must not invoke endpoints");
    }

    @Schema(name = "BetaModel")
    public static class BetaModel {
        public String betaOnly;
    }

    @OpenAPIDefinition(info = @Info(title = TITLE, version = "2.0"))
    public static class BetaApplication extends jakarta.ws.rs.core.Application {
    }
}
