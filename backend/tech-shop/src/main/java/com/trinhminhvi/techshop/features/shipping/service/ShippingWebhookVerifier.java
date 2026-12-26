package com.trinhminhvi.techshop.features.shipping.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.trinhminhvi.techshop.exception.ErrorCode;
import com.trinhminhvi.techshop.exception.UnauthorizedException;

/**
 * Verifies HMAC-SHA256 webhook signatures using constant-time comparison.
 */
@Component
public class ShippingWebhookVerifier {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final String webhookSecret;

    public ShippingWebhookVerifier(
            @Value("${shipping.webhook.secret:dev-shipping-webhook-secret}") String webhookSecret) {
        this.webhookSecret = webhookSecret;
    }

    public String sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute shipping webhook signature.", ex);
        }
    }

    public void verify(String payload, String providedSignature) {
        if (providedSignature == null || providedSignature.isBlank()) {
            throw new UnauthorizedException(ErrorCode.INVALID_SHIPPING_WEBHOOK_SIGNATURE);
        }
        String expected = sign(payload);
        boolean valid = MessageDigest.isEqual(
                expected.toLowerCase().getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            throw new UnauthorizedException(ErrorCode.INVALID_SHIPPING_WEBHOOK_SIGNATURE);
        }
    }
}
