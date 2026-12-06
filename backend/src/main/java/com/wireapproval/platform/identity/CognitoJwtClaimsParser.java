package com.wireapproval.platform.identity;

import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.error.UnauthorizedException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Cognito access/id token payloads after API Gateway JWT verification.
 * Signature is not re-checked here — the HTTP API authorizer already enforced it.
 */
public final class CognitoJwtClaimsParser {
    private static final Pattern BEARER = Pattern.compile("^Bearer\\s+(\\S+)$", Pattern.CASE_INSENSITIVE);

    private CognitoJwtClaimsParser() {
    }

    public static Optional<String> tryUserId(String authorizationHeader) {
        return payload(authorizationHeader).flatMap(CognitoJwtClaimsParser::userIdFromPayload);
    }

    public static Optional<Role> tryRole(String authorizationHeader) {
        return payload(authorizationHeader).flatMap(CognitoJwtClaimsParser::roleFromPayload);
    }

    public static Optional<String> tryEmail(String authorizationHeader) {
        return payload(authorizationHeader)
                .map(json -> extractJsonString(json, "email"))
                .filter(email -> email != null && !email.isBlank())
                .map(String::trim);
    }

    /**
     * Tenant allow-list from Cognito group membership ({@code tenant_<id>}), not custom attributes.
     */
    public static List<String> tryAllowedTenants(String authorizationHeader) {
        return payload(authorizationHeader)
                .map(CognitoJwtClaimsParser::tenantsFromPayload)
                .orElse(List.of());
    }

    public static boolean looksLikeCognito(String authorizationHeader) {
        return payload(authorizationHeader)
                .map(json -> json.contains("cognito-idp.") || json.contains("\"token_use\""))
                .orElse(false);
    }

    private static Optional<String> payload(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = BEARER.matcher(authorizationHeader.trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String[] parts = matcher.group(1).split("\\.");
        if (parts.length < 2) {
            return Optional.empty();
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(pad(parts[1]));
            return Optional.of(new String(decoded, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Bearer token could not be parsed.");
        }
    }

    private static Optional<String> userIdFromPayload(String json) {
        String username = extractJsonString(json, "username");
        if (username != null && !username.isBlank()) {
            return Optional.of(username.trim());
        }
        String email = extractJsonString(json, "email");
        if (email != null && !email.isBlank()) {
            return Optional.of(email.trim());
        }
        String sub = extractJsonString(json, "sub");
        if (sub != null && !sub.isBlank()) {
            return Optional.of(sub.trim());
        }
        return Optional.empty();
    }

    private static Optional<Role> roleFromPayload(String json) {
        String customRole = extractJsonString(json, "custom:role");
        if (customRole != null) {
            return parseRole(customRole);
        }
        String groupsBody = cognitoGroupsBody(json);
        if (groupsBody != null) {
            Matcher roleInGroup = Pattern.compile("\"role_([A-Z0-9_]+)\"").matcher(groupsBody);
            if (roleInGroup.find()) {
                return parseRole(roleInGroup.group(1));
            }
        }
        return Optional.empty();
    }

    private static List<String> tenantsFromPayload(String json) {
        String groupsBody = cognitoGroupsBody(json);
        if (groupsBody == null) {
            return List.of();
        }
        Matcher tenantInGroup = Pattern.compile("\"tenant_([a-z0-9_]+)\"").matcher(groupsBody);
        List<String> tenants = new ArrayList<>();
        while (tenantInGroup.find()) {
            tenants.add(tenantInGroup.group(1));
        }
        return List.copyOf(tenants);
    }

    private static String cognitoGroupsBody(String json) {
        Matcher groups = Pattern.compile("\"cognito:groups\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(json);
        if (!groups.find()) {
            return null;
        }
        return groups.group(1);
    }

    private static Optional<Role> parseRole(String raw) {
        try {
            Role role = Role.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            if (role == Role.SYSTEM) {
                throw new UnauthorizedException("SYSTEM is not a caller role.");
            }
            return Optional.of(role);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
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
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1);
    }
}
