// SPDX-License-Identifier: Apache-2.0
package com.guicedee.guicedservlets.openapi.implementations.test;

import com.guicedee.guicedservlets.openapi.services.OpenApiModelSelection;
import org.junit.jupiter.api.Test;

import static com.guicedee.guicedservlets.openapi.services.OpenApiModelSelection.MICROPROFILE;
import static com.guicedee.guicedservlets.openapi.services.OpenApiModelSelection.SWAGGER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The exact selection rule, as a table: one model is chosen, never both. */
class OpenApiModelSelectionTest {

    @Test
    void autoSelectsTheMicroProfileModelOnlyWhenThatModuleIsPresent() {
        for (String auto : new String[] {null, "", "  ", "auto", "AUTO", " Auto "}) {
            assertEquals(MICROPROFILE, OpenApiModelSelection.resolve(auto, true), "present, setting '" + auto + "'");
            assertEquals(SWAGGER, OpenApiModelSelection.resolve(auto, false), "absent, setting '" + auto + "'");
        }
    }

    @Test
    void swaggerOverrideWinsEvenWhenTheMicroProfileModuleIsPresent() {
        assertEquals(SWAGGER, OpenApiModelSelection.resolve("swagger", true));
        assertEquals(SWAGGER, OpenApiModelSelection.resolve("Swagger", false));
    }

    @Test
    void microProfileOverrideNeedsTheModuleAndNeverFallsBackSilently() {
        assertEquals(MICROPROFILE, OpenApiModelSelection.resolve("microprofile", true));
        var failure = assertThrows(IllegalStateException.class, () -> OpenApiModelSelection.resolve("microprofile", false));
        assertTrue(failure.getMessage().contains("microprofile-openapi"), failure.getMessage());
    }

    @Test
    void unknownValuesFailFastAndNameTheAcceptedValues() {
        var failure = assertThrows(IllegalArgumentException.class, () -> OpenApiModelSelection.resolve("both", true));
        assertTrue(failure.getMessage().contains("auto, microprofile or swagger"), failure.getMessage());
    }

    @Test
    void presenceFollowsTheModuleGraph() {
        // The test module requires com.guicedee.microprofile.openapi.
        assertTrue(OpenApiModelSelection.microProfilePresent());
        assertEquals(MICROPROFILE, OpenApiModelSelection.current());
    }
}
