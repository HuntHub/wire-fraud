package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Sole reader of caller identity headers / bearer tokens.
 * Local desk: {@code X-User-Id} + {@code X-User-Role}.
 * AWS: Cognito JWT required at API Gateway; persona headers select the demo actor after login.
 */
@Component
public class RequestIdentityResolver {
    public ActorContext resolve(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        String headerUserId = blankToNull(request.getHeader("X-User-Id"));
        String headerRole = blankToNull(request.getHeader("X-User-Role"));

        if (headerUserId != null && headerRole != null) {
            return new ActorContext(headerUserId, parseRole(headerRole));
        }

        if (CognitoJwtClaimsParser.looksLikeCognito(authorization)) {
            String userId = CognitoJwtClaimsParser.tryUserId(authorization)
                    .orElseThrow(() -> new UnauthorizedException("Cognito token missing subject."));
            Role role = CognitoJwtClaimsParser.tryRole(authorization)
                    .orElseThrow(() -> new UnauthorizedException(
                            "Cognito token has no role claim; send X-User-Role for desk personas."));
            return new ActorContext(userId, role);
        }

        return BearerIdentityClaimsParser.tryParse(authorization)
                .orElseThrow(() -> new UnauthorizedException(
                        "X-User-Id and X-User-Role are required (or a valid Authorization Bearer)."));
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
