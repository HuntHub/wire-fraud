package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RequestIdentityResolverTest {
    private final RequestIdentityResolver resolver = new RequestIdentityResolver();

    @Test
    void cognitoRejectsForeignTenant() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", cognitoBearer("desk-operator", "tenant_northstar", "role_CONTROLLER"));
        request.addHeader("X-Tenant-Id", "harbor");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () -> resolver.resolve(request));
        assertEquals("Tenant is not allowed for this identity.", ex.getMessage());
    }

    @Test
    void cognitoUsesTokenActorAndIgnoresPersonaHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(
                "Authorization",
                cognitoBearer("carol", "tenant_northstar", "tenant_harbor", "role_FINANCE_MANAGER"));
        request.addHeader("X-Tenant-Id", "harbor");
        request.addHeader("X-User-Id", "eve");
        request.addHeader("X-User-Role", "VP_FINANCE");

        ActorContext actor = resolver.resolve(request);

        assertEquals("carol", actor.userId());
        assertEquals(Role.FINANCE_MANAGER, actor.role());
        assertEquals("harbor", actor.tenantId());
    }

    @Test
    void cognitoDefaultsToSoleAllowedTenantWhenHeaderAbsent() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", cognitoBearer("alice", "tenant_harbor", "role_SUBMITTER"));

        ActorContext actor = resolver.resolve(request);

        assertEquals("harbor", actor.tenantId());
        assertEquals("alice", actor.userId());
        assertEquals(Role.SUBMITTER, actor.role());
    }

    @Test
    void cognitoRejectsMissingRoleGroup() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", cognitoBearer("desk-operator", "tenant_northstar"));
        request.addHeader("X-Tenant-Id", "northstar");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () -> resolver.resolve(request));
        assertEquals("Cognito token has no role group (expected role_<ROLE>).", ex.getMessage());
    }

    @Test
    void localStillRequiresTenantHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-User-Id", "alice");
        request.addHeader("X-User-Role", "SUBMITTER");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () -> resolver.resolve(request));
        assertEquals("X-Tenant-Id is required.", ex.getMessage());
    }

    @Test
    void localAcceptsRequiredTenantHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Tenant-Id", "northstar");
        request.addHeader("X-User-Id", "alice");
        request.addHeader("X-User-Role", "SUBMITTER");

        ActorContext actor = resolver.resolve(request);

        assertEquals("northstar", actor.tenantId());
        assertEquals("alice", actor.userId());
        assertEquals(Role.SUBMITTER, actor.role());
    }

    private static String cognitoBearer(String username, String... groups) {
        StringBuilder groupJson = new StringBuilder();
        for (int i = 0; i < groups.length; i++) {
            if (i > 0) {
                groupJson.append(',');
            }
            groupJson.append('"').append(groups[i]).append('"');
        }
        String payloadJson = """
                {
                  "token_use":"access",
                  "username":"%s",
                  "cognito:groups":[%s]
                }
                """.formatted(username, groupJson);
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + header + "." + payload + ".sig";
    }
}
