package com.funwindo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "funwindo")
public record FunWindoProperties(
        String baseUrl,
        String gatewayProvider,
        String gatewayKeyId,
        String gatewayKeySecret,
        String webhookSecret,
        String qrSigningSecret,
        int reservationMinutes,
        BigDecimal platformFeePercent,
        BigDecimal gstPercent,
        String supportEmail,
        String supportWhatsappNumber,
        String instagramHandle
) {
}
