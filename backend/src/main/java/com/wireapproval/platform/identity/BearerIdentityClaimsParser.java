package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optional bearer identity for non-header callers. Expects
 * {@code Authorization: Bearer <base64url({"userId":"...","role":"..."})>}
 * (unsigned demo JWT payload). Prefer {@link RequestIdentityResolver} headers for the local desk.
 */
public final class BearerIdentityClaimsParser {
    private static final Pattern BEARER = Pattern.compile("^Bearer\\s+(\\S+)$", Pattern.CASE_INSENSITIVE);

    private BearerIdentityClaimsParser() {
    }

    public static Optional<ActorContext> tryParse(String authorizationHeader, String tenantId) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = BEARER.matcher(authorizationHeader.trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String token = matcher.group(1);
        String payloadPart;
        if (token.contains(".")) {
            String[] parts = token.split("\\.", 3);
            payloadPart = parts.length >= 2 ? parts[1] : parts[0];
        } else {
            payloadPart = token;
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(pad(payloadPart));
            String json = new String(decoded, StandardCharsets.UTF_8);
            String userId = extractJsonString(json, "userId");
            String roleRaw = extractJsonString(json, "role");
            if (userId == null || roleRaw == null) {
                throw new UnauthorizedException("Bearer token missing userId or role.");
            }
            Role role = Role.valueOf(roleRaw.trim());
            if (role == Role.SYSTEM) {
                throw new UnauthorizedException("SYSTEM is not a caller role.");
            }
            return Optional.of(new ActorContext(userId.trim(), role, tenantId));
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Bearer token could not be parsed.");
        }
    }

    private static String pad(String value) {
        int mod = value.length() % 4;
        if (mod == 0) {
            return value;
        }
        return value + "====".substring(mod);
    }

    private static String extractJsonString(String json, String key) {
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1);
    }
}