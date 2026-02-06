package com.ecomm.app.ecomm.security;

// Wait, I cannot use Jwts without dependency. I must implement manually using Mac.

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

@Component
public class JwtUtils {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    // 24 hours
    private int jwtExpirationMs = 86400000;

    public String generateJwtToken(Authentication authentication) {
        UserDetails userPrincipal = (UserDetails) authentication.getPrincipal();

        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + userPrincipal.getUsername() + "\",\"exp\":"
                        + (System.currentTimeMillis() + jwtExpirationMs) / 1000 + "}")
                        .getBytes(StandardCharsets.UTF_8));

        String signature = hmacSha256(header + "." + payload, jwtSecret);
        return header + "." + payload + "." + signature;
    }

    public String getUserNameFromJwtToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3)
                return null;
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            // Simple string search for sub (robust JSON parsing is better but no lib
            // available)
            // Payload example: {"sub":"username","exp":123456}
            int subIndex = payload.indexOf("\"sub\":\"");
            if (subIndex == -1)
                return null;
            int start = subIndex + 7;
            int end = payload.indexOf("\"", start);
            return payload.substring(start, end);
        } catch (Exception e) {
            return null;
        }
    }

    public boolean validateJwtToken(String authToken) {
        try {
            String[] parts = authToken.split("\\.");
            if (parts.length != 3)
                return false;
            String header = parts[0];
            String payload = parts[1];
            String signature = parts[2];

            String expectedSignature = hmacSha256(header + "." + payload, jwtSecret);
            if (!signature.equals(expectedSignature))
                return false;

            // Check expiration
            String decodedPayload = new String(Base64.getUrlDecoder().decode(payload));
            int expIndex = decodedPayload.indexOf("\"exp\":");
            if (expIndex != -1) {
                int start = expIndex + 6;
                int end = decodedPayload.indexOf("}", start);
                // Handle potential comma if there are more fields
                int commaIndex = decodedPayload.indexOf(",", start);
                if (commaIndex != -1 && commaIndex < end)
                    end = commaIndex;

                long exp = Long.parseLong(decodedPayload.substring(start, end).trim());
                if (System.currentTimeMillis() / 1000 > exp)
                    return false;
            }

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String hmacSha256(String data, String secret) {
        try {
            byte[] hash = secret.getBytes(StandardCharsets.UTF_8);
            Mac sha256Hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(hash, "HmacSHA256");
            sha256Hmac.init(secretKey);
            byte[] signedBytes = sha256Hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signedBytes);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new RuntimeException("Error signing JWT", e);
        }
    }
}
