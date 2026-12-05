package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.Role;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CognitoJwtClaimsParserTest {
    @Test
    void tryRoleReadsRoleGroup() {
        String authorization = cognitoBearer("""
                {
                  "token_use":"access",
                  "username":"carol",
                  "cognito:groups":["tenant_northstar","role_FINANCE_MANAGER"]
                }
                """);

        assertEquals(Role.FINANCE_MANAGER, CognitoJwtClaimsParser.tryRole(authorization).orElseThrow());
    }

    @Test
    void tryAllowedTenantsReadsTenantGroups() {
        String authorization = cognitoBearer("""
                {
                  "token_use":"access",
                  "cognito:groups":["tenant_northstar","role_SUBMITTER","tenant_harbor"]
                }
                """);

        assertEquals(List.of("northstar", "harbor"), CognitoJwtClaimsParser.tryAllowedTenants(authorization));
    }

    @Test
    void tryAllowedTenantsEmptyWithoutTenantGroups() {
        String authorization = cognitoBearer("""
                {
                  "token_use":"access",
                  "cognito:groups":["role_CONTROLLER"]
                }
                """);

        assertTrue(CognitoJwtClaimsParser.tryAllowedTenants(authorization).isEmpty());
    }

    @Test
    void tryAllowedTenantsEmptyWithoutBearer() {
        assertTrue(CognitoJwtClaimsParser.tryAllowedTenants(null).isEmpty());
        assertTrue(CognitoJwtClaimsParser.tryAllowedTenants("").isEmpty());
    }

    private static String cognitoBearer(String payloadJson) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + header + "." + payload + ".sig";
    }
}
