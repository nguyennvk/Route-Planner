package com.planner.route_planner_api.feature.feedback;

import org.springframework.boot.context.properties.ConfigurationProperties;

// feedback.mail.to in application.properties, filled from .env. Empty turns emailing feedback off:
// it's still saved, and you can read it from the feedback table. The sender is Brevo's (brevo.*)
@ConfigurationProperties(prefix = "feedback.mail")
public record FeedbackMailProperties(
    String to           // where feedback goes: your inbox
) {
    public boolean configured() {
        return to != null && !to.isBlank();
    }
}
