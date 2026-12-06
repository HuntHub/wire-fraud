package com.wireapproval.features.invites.v1;

import com.wireapproval.shared.error.UnauthorizedException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class InviteHmac {
    private static final Set<String> TENANTS = Set.of("northstar", "harbor");
    private static final Set<String> ROLES = Set.of(
            "SUBMITTER", "CALLBACK_OFFICER", "FINANCE_MANAGER", "CONTROLLER", "VP_FINANCE");

    private InviteHmac() {
    }

    static String mint(String secret, String tenantId, String role, String email, long ttlSeconds, Clock clock) {
        requireSecret(secret);
        String tenant = requireTenant(tenantId);
        String normalizedRole = requireRole(role);
        long exp = clock.instant().getEpochSecond() + ttlSeconds;
        String emailNorm = requireEmail(email);
        String json = "{\"v\":1,\"tenantId\":\"" + tenant + "\",\"role\":\"" + normalizedRole + "\","
                + "\"email\":\"" + escapeJson(emailNorm) + "\","
                + "\"exp\":" + exp + ",\"jti\":\"" + UUID.randomUUID() + "\"}";
        String payload = base64Url(json.getBytes(StandardCharsets.UTF_8));
        return payload + "." + base64Url(hmac(secret, payload));
    }

    static InviteToken verify(String secret, String token, Clock clock) {
        requireSecret(secret);
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Invite token is required.");
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 2) {
            throw new UnauthorizedException("Invite token is malformed.");
        }
        byte[] expected = hmac(secret, parts[0]);
        byte[] actual = base64UrlDecode(parts[1]);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new UnauthorizedException("Invite token signature is invalid.");
        }
        InviteToken invite = parse(new String(base64UrlDecode(parts[0]), StandardCharsets.UTF_8));
        if (invite.exp() < clock.instant().getEpochSecond()) {
            throw new UnauthorizedException("Invite token has expired.");
        }
        requireTenant(invite.tenantId());
        requireRole(invite.role());
        return invite;
    }

    private static InviteToken parse(String json) {
        int v = (int) longField(json, "v");
        if (v != 1) {
            throw new UnauthorizedException("Unsupported invite version.");
        }
        return new InviteToken(
                v,
                stringField(json, "tenantId"),
                stringField(json, "role"),
                requireEmail(stringField(json, "email")),
                longField(json, "exp"),
                stringField(json, "jti"));
    }

    private static String stringField(String json, String name) {
        String value = optionalStringField(json, name);
        if (value == null || value.isBlank()) {
            throw new UnauthorizedException("Invite missing " + name + ".");
        }
        return value;
    }

    private static String optionalStringField(String json, String name) {
        String key = "\"" + name + "\"";
        int idx = json.indexOf(key);
        if (idx < 0) {
            return null;
        }
        int colon = json.indexOf(':', idx + key.length());
        int startQuote = json.indexOf('"', colon + 1);
        if (startQuote < 0) {
            return null;
        }
        int endQuote = json.indexOf('"', startQuote + 1);
        if (endQuote < 0) {
            return null;
        }
        return json.substring(startQuote + 1, endQuote);
    }

    private static long longField(String json, String name) {
        String key = "\"" + name + "\"";
        int idx = json.indexOf(key);
        if (idx < 0) {
            throw new UnauthorizedException("Invite missing " + name + ".");
        }
        int colon = json.indexOf(':', idx + key.length());
        int start = colon + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)))) {
            end++;
        }
        return Long.parseLong(json.substring(start, end));
    }

    private static byte[] hmac(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Invite HMAC failed.", ex);
        }
    }

    private static void requireSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new UnauthorizedException("Invite signing is not configured.");
        }
    }

    private static String requireTenant(String tenantId) {
        String normalized = tenantId.trim().toLowerCase(Locale.ROOT);
        if (!TENANTS.contains(normalized)) {
            throw new UnauthorizedException("Invite tenant is not allowed.");
        }
        return normalized;
    }

    private static String requireRole(String role) {
        String normalized = role.trim().toUpperCase(Locale.ROOT);
        if (!ROLES.contains(normalized)) {
            throw new UnauthorizedException("Invite role is not allowed.");
        }
        return normalized;
    }

    static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String requireEmail(String email) {
        String normalized = normalizeEmail(email);
        if (normalized == null || !normalized.contains("@")) {
            throw new UnauthorizedException("Invite email is required.");
        }
        return normalized;
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] base64UrlDecode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }
}
