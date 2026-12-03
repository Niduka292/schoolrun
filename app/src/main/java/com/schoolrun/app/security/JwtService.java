package com.schoolrun.app.security;

import com.schoolrun.app.enums.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class JwtService {

    private static final String HMAC_ALGO = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private final byte[] secretKey;
    private final long accessExpirationSeconds;
    private final long refreshExpirationSeconds;
    private final Map<String, Long> revokedTokens = new ConcurrentHashMap<>();

    public JwtService(
            @Value("${app.jwt.secret:schoolrun-dev-secret-key-change-in-production-at-least-32-bytes}") String secret,
            @Value("${app.jwt.access-expiration-seconds:3600}") long accessExpirationSeconds,
            @Value("${app.jwt.refresh-expiration-seconds:604800}") long refreshExpirationSeconds
    ) {
        this.secretKey = secret.getBytes(StandardCharsets.UTF_8);
        this.accessExpirationSeconds = accessExpirationSeconds;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
    }

    public String generateAccessToken(Long userId, String email, Set<Role> roles) {
        return generateToken(userId, email, roles, "access", accessExpirationSeconds);
    }

    public String generateRefreshToken(Long userId, String email, Set<Role> roles) {
        return generateToken(userId, email, roles, "refresh", refreshExpirationSeconds);
    }

    public long getAccessExpirationSeconds() {
        return accessExpirationSeconds;
    }

    private String generateToken(Long userId, String email, Set<Role> roles, String type, long ttlSeconds) {
        long now = Instant.now().getEpochSecond();
        long exp = now + ttlSeconds;
        String rolesCsv = roles.stream().map(Enum::name).sorted().collect(Collectors.joining(","));

        String payloadJson = "{"
                + "\"sub\":\"" + escapeJson(email) + "\","
                + "\"uid\":" + userId + ","
                + "\"roles\":\"" + escapeJson(rolesCsv) + "\","
                + "\"type\":\"" + type + "\","
                + "\"iat\":" + now + ","
                + "\"exp\":" + exp + ","
                + "\"jti\":\"" + UUID.randomUUID() + "\""
                + "}";

        String encodedHeader = base64UrlEncode(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
        String encodedPayload = base64UrlEncode(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = base64UrlEncode(hmacSha256(signingInput));
        return signingInput + "." + signature;
    }

    public Optional<TokenClaims> parseAndValidate(String token, String expectedType) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }

        String signingInput = parts[0] + "." + parts[1];
        byte[] expectedSig = hmacSha256(signingInput);
        byte[] actualSig;
        try {
            actualSig = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (!MessageDigest.isEqual(expectedSig, actualSig)) {
            return Optional.empty();
        }

        String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        Map<String, String> fields = parseFlatJson(payloadJson);

        String type = fields.get("type");
        if (!Objects.equals(expectedType, type)) {
            return Optional.empty();
        }

        long exp;
        long uid;
        try {
            exp = Long.parseLong(fields.getOrDefault("exp", "0"));
            uid = Long.parseLong(fields.getOrDefault("uid", "0"));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }

        long now = Instant.now().getEpochSecond();
        if (exp <= now) {
            return Optional.empty();
        }

        String jti = fields.get("jti");
        if (jti != null && revokedTokens.containsKey(jti)) {
            return Optional.empty();
        }

        String email = fields.get("sub");
        if (email == null || email.isBlank() || uid <= 0) {
            return Optional.empty();
        }

        Set<Role> roles = Arrays.stream(fields.getOrDefault("roles", "").split(","))
                .filter(s -> !s.isBlank())
                .map(Role::valueOf)
                .collect(Collectors.toSet());

        return Optional.of(new TokenClaims(uid, email, roles, type, jti, exp));
    }

    public void revokeToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return;
        }
        try {
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Map<String, String> fields = parseFlatJson(payloadJson);
            String jti = fields.get("jti");
            long exp = Long.parseLong(fields.getOrDefault("exp", "0"));
            if (jti != null && !jti.isBlank()) {
                revokedTokens.put(jti, exp);
            }
            long now = Instant.now().getEpochSecond();
            revokedTokens.entrySet().removeIf(entry -> entry.getValue() < now);
        } catch (Exception ignored) {
            // Ignore malformed tokens on logout
        }
    }

    private byte[] hmacSha256(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secretKey, HMAC_ALGO));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute HMAC-SHA256", e);
        }
    }

    private String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String escapeJson(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Map<String, String> parseFlatJson(String json) {
        Map<String, String> result = new HashMap<>();
        String trimmed = json.trim();
        if (trimmed.startsWith("{")) trimmed = trimmed.substring(1);
        if (trimmed.endsWith("}")) trimmed = trimmed.substring(0, trimmed.length() - 1);

        int i = 0;
        int len = trimmed.length();
        while (i < len) {
            while (i < len && (trimmed.charAt(i) == ' ' || trimmed.charAt(i) == ',')) i++;
            if (i >= len || trimmed.charAt(i) != '"') break;
            int keyStart = i + 1;
            int keyEnd = trimmed.indexOf('"', keyStart);
            if (keyEnd < 0) break;
            String key = trimmed.substring(keyStart, keyEnd);
            i = keyEnd + 1;
            while (i < len && (trimmed.charAt(i) == ' ' || trimmed.charAt(i) == ':')) i++;
            if (i >= len) break;
            if (trimmed.charAt(i) == '"') {
                StringBuilder val = new StringBuilder();
                i++;
                while (i < len && trimmed.charAt(i) != '"') {
                    if (trimmed.charAt(i) == '\\' && i + 1 < len) {
                        i++;
                    }
                    val.append(trimmed.charAt(i));
                    i++;
                }
                i++;
                result.put(key, val.toString());
            } else {
                int valStart = i;
                while (i < len && trimmed.charAt(i) != ',' && trimmed.charAt(i) != ' ') i++;
                result.put(key, trimmed.substring(valStart, i));
            }
        }
        return result;
    }

    public record TokenClaims(
            Long userId,
            String email,
            Set<Role> roles,
            String type,
            String jti,
            long expiresAt
    ) {
    }
}
