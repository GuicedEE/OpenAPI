// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations;

import com.guicedee.microprofile.openapi.MicroProfileOpenApi;

/**
 * The only place that links to {@code com.guicedee.microprofile.openapi}. It is loaded only when the MicroProfile
 * model is selected, so the module works without {@code microprofile-openapi} on the module path.
 */
final class MicroProfileDocument {
    private MicroProfileDocument() {
    }

    static String json() {
        return MicroProfileOpenApi.json();
    }

    static String yaml() {
        return MicroProfileOpenApi.yaml();
    }
}
