package com.wireapproval.api.identity;

import com.wireapproval.domain.ActorContext;
import com.wireapproval.domain.Role;
import com.wireapproval.service.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class RequestIdentityResolver {
    public ActorContext resolve(HttpServletRequest request) {
        String userId = request.getHeader("X-User-Id");
        String roleHeader = request.getHeader("X-User-Role");
        if (userId == null || userId.isBlank() || roleHeader == null || roleHeader.isBlank()) {
            throw new UnauthorizedException("X-User-Id and X-User-Role are required.");
        }
        Role role;
        try {
            role = Role.valueOf(roleHeader.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown role " + roleHeader.trim() + ".");
        }
        if (role == Role.SYSTEM) {
            throw new UnauthorizedException("SYSTEM is not a caller role.");
        }
        return new ActorContext(userId.trim(), role);
    }
}
