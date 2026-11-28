package com.planner.route_planner_api.common.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

// brevo.* in application.properties, filled from .env. Empty key or sender turns emailing off
@ConfigurationProperties(prefix = "brevo")
public record BrevoProperties(
    String apiKey,          // SMTP & API -> API Keys in Brevo; starts with xkeysib-
    String senderEmail,     // must be a verified sender in Brevo (Senders page)
    String senderName       // what the inbox shows as "from"
) {
    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && senderEmail != null && !senderEmail.isBlank();
    }
}
