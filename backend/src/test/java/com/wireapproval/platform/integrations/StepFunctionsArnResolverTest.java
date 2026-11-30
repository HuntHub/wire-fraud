package com.wireapproval.platform.integrations;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StepFunctionsArnResolverTest {
    private static final String PREFIX =
            "arn:aws:states:us-east-1:123456789012:stateMachine:WireApprovalStateMachine";

    @Test
    void extractsNumericVersionAndVersionTagFromSlicePackages() {
        assertEquals(
                1,
                VersionedGatewaySelector.extractVersion(
                        "com.wireapproval.features.vendors.v1.VendorDirectoryService"));
        assertEquals(
                12,
                VersionedGatewaySelector.extractVersion(
                        "com.wireapproval.features.vendors.v12.VendorDirectoryService"));
        assertEquals(
                "v1",
                VersionedGatewaySelector.extractVersionTag(
                        com.wireapproval.features.transfers.v1.TransfersSliceConfig.class));
        assertEquals(
                10,
                List.of(
                                "com.wireapproval.features.vendors.v1.A",
                                "com.wireapproval.features.vendors.v10.B",
                                "com.wireapproval.features.vendors.v2.C")
                        .stream()
                        .mapToInt(VersionedGatewaySelector::extractVersion)
                        .max()
                        .orElse(0));
    }

    @Test
    void derivesVersionedArnsFromPrefixForV1ThroughVN() {
        Map<String, String> env = Map.of("STATE_MACHINE_ARN_PREFIX", PREFIX);
        assertEquals(PREFIX, StepFunctionsArnResolver.resolve("v1", env::get));
        assertEquals(PREFIX + "-v2", StepFunctionsArnResolver.resolve("v2", env::get));
        assertEquals(PREFIX + "-v10", StepFunctionsArnResolver.resolve("v10", env::get));
    }

    @Test
    void explicitPerVersionEnvOverridesPrefix() {
        Map<String, String> env = Map.of(
                "STATE_MACHINE_ARN_PREFIX", PREFIX,
                "STATE_MACHINE_ARN_V3", "arn:aws:states:us-east-1:123456789012:stateMachine:CustomV3");
        assertEquals(
                "arn:aws:states:us-east-1:123456789012:stateMachine:CustomV3",
                StepFunctionsArnResolver.resolve("v3", env::get));
    }

    @Test
    void throwsClearExceptionWhenUnconfigured() {
        Map<String, String> empty = Map.of();
        assertThrows(IllegalStateException.class, () -> StepFunctionsArnResolver.resolve("v2", empty::get));
    }
}
