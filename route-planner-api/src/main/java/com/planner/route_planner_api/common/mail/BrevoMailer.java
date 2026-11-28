package com.planner.route_planner_api.common.mail;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

// Sends one email through Brevo's HTTP API (POST /v3/smtp/email). HTTPS, not SMTP: Render's free plan blocks
// the SMTP ports, and this is ordinary web traffic
@Component
public class BrevoMailer {
    private static final Logger log = LoggerFactory.getLogger(BrevoMailer.class);

    private final BrevoProperties props;
    private final RestClient http;

    public BrevoMailer(BrevoProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(10));   // don't hold an async thread forever if Brevo hangs
        timeouts.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder()
            .baseUrl("https://api.brevo.com/v3")
            .defaultHeader("api-key", props.apiKey() == null ? "" : props.apiKey())   // Brevo's auth header
            .requestFactory(timeouts)
            .build();
    }

    public boolean configured() {
        return props.configured();
    }

    // The same email twice: plain text and HTML. Inboxes show the HTML; text-only clients and some spam filters
    // read the text. replyTo may be null. true when Brevo accepted it. Never throws: the caller decides what a
    // failure means
    public boolean send(String to, String subject, String text, String html, String replyTo) {
        if (!props.configured()) {
            log.info("Emailing is off (set BREVO_API_KEY and BREVO_SENDER_EMAIL); not sending '{}'", subject);
            return false;
        }
        Map<String, Object> body = new HashMap<>();
        body.put("sender", Map.of("name", senderName(), "email", props.senderEmail()));
        body.put("to", List.of(Map.of("email", to)));
        body.put("subject", subject);
        body.put("textContent", text);
        body.put("htmlContent", html);
        if (replyTo != null && !replyTo.isBlank()) {
            body.put("replyTo", Map.of("email", replyTo));   // Map.of can't hold null, hence the HashMap and the if
        }
        try {
            http.post().uri("/smtp/email")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();                          // 4xx/5xx throw RestClientResponseException
            return true;
        } catch (RestClientResponseException ex) {
            // Brevo's own reason, e.g. an unverified sender or an invalid key
            log.warn("Brevo refused '{}': {} {}", subject, ex.getStatusCode(), ex.getResponseBodyAsString());
            return false;
        } catch (RestClientException ex) {
            log.warn("Couldn't reach Brevo for '{}'", subject, ex);   // timeout, DNS, network
            return false;
        }
    }

    private String senderName() {
        return props.senderName() == null || props.senderName().isBlank() ? "Route Scheduler" : props.senderName();
    }
}
