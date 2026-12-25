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

/** Deployment "alpha": a resource, a model type and an application definition that no other deployment may see. */
@Path("/alpha-resource")
@Produces("application/json")
public class AlphaResource {
    public static final String TITLE = "Alpha Deployment";

    @GET
    @APIResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = AlphaModel.class)))
    public AlphaModel get() {
        throw new AssertionError("Spec generation must not invoke endpoints");
    }

    @Schema(name = "AlphaModel")
    public static class AlphaModel {
        public String alphaOnly;
    }

    @OpenAPIDefinition(info = @Info(title = TITLE, version = "1.0"))
    public static class AlphaApplication extends jakarta.ws.rs.core.Application {
    }
}
