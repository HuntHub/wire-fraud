package com.wireapproval.platform.web;

import com.wireapproval.platform.identity.RequestIdentityResolver;
import com.wireapproval.platform.identity.TenantScope;
import com.wireapproval.shared.domain.ActorContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TenantScopeFilter extends OncePerRequestFilter {
    private final RequestIdentityResolver identity;

    public TenantScopeFilter(RequestIdentityResolver identity) {
        this.identity = identity;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if ("/health".equals(path)) {
            return true;
        }
        // Invite redeem attaches Cognito groups; identity is not fully formed yet.
        if (path.startsWith("/api/v2/invites/")) {
            return true;
        }
        return path.startsWith("/api/local/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        ActorContext actor = identity.resolve(request);
        TenantScope.set(actor.tenantId());
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantScope.clear();
        }
    }
}