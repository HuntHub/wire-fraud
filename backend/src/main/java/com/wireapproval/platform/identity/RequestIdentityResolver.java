package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Sole reader of caller identity headers / bearer tokens.
 * Local desk: {@code X-User-Id}, {@code X-User-Role}, and required {@code X-Tenant-Id}.
 * AWS: Cognito JWT required at API Gateway; persona headers select the demo actor after login.
 * Every desk {@link ActorContext} carries the resolved tenant id for downstream isolation.
 */
@Component
public class RequestIdentityResolver {
    public ActorContext resolve(HttpServletRequest request) {
        String tenantId = requireDeskTenant(request);
        String authorization = request.getHeader("Authorization");
        String headerUserId = blankToNull(request.getHeader("X-User-Id"));
        String headerRole = blankToNull(request.getHeader("X-User-Role"));

        if (headerUserId != null && headerRole != null) {
            return new ActorContext(headerUserId, parseRole(headerRole), tenantId);
        }

        if (CognitoJwtClaimsParser.looksLikeCognito(authorization)) {
            String userId = CognitoJwtClaimsParser.tryUserId(authorization)
                    .orElseThrow(() -> new UnauthorizedException("Cognito token missing subject."));
            Role role = CognitoJwtClaimsParser.tryRole(authorization)
                    .orElseThrow(() -> new UnauthorizedException(
                            "Cognito token has no role claim; send X-User-Role for desk personas."));
            return new ActorContext(userId, role, tenantId);
        }

        return BearerIdentityClaimsParser.tryParse(authorization, tenantId)
                .orElseThrow(() -> new UnauthorizedException(
                        "X-User-Id and X-User-Role are required (or a valid Authorization Bearer)."));
    }

    private static String requireDeskTenant(HttpServletRequest request) {
        String tenantId = blankToNull(request.getHeader("X-Tenant-Id"));
        if (tenantId == null) {
            throw new UnauthorizedException("X-Tenant-Id is required.");
        }
        if ("_system".equals(tenantId)) {
            throw new UnauthorizedException("_system is not a desk tenant.");
        }
        return tenantId;
    }

    private static Role parseRole(String roleHeader) {
        try {
            Role role = Role.valueOf(roleHeader.trim());
            if (role == Role.SYSTEM) {
                throw new UnauthorizedException("SYSTEM is not a caller role.");
            }
            return role;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown role " + roleHeader.trim() + ".");
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}