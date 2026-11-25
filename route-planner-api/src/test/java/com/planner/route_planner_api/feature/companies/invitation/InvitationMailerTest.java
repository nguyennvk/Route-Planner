package com.planner.route_planner_api.feature.companies.invitation;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.planner.route_planner_api.feature.companies.MemberRole;
import com.planner.route_planner_api.feature.feedback.FeedbackMailProperties;

// Plain unit test, no Spring context: it only renders the HTML, nothing is sent
class InvitationMailerTest {

    private final InvitationMailer mailer =
        new InvitationMailer(new FeedbackMailProperties(null, null, null, 587, null, null));

    private static InvitationEmail email(String company, MemberRole role) {
        return new InvitationEmail("someone@example.com", company, "Khoi", role,
            "https://app.example.com/invite/abc123", Instant.parse("2026-12-03T09:30:00Z"));
    }

    @Test
    void fillsEveryPlaceholder() throws Exception {
        String html = mailer.html(email("Maple Deliveries", MemberRole.driver));

        assertThat(html).doesNotContain("{{");
        assertThat(html).contains("Join Maple Deliveries", "as a driver", "href=\"https://app.example.com/invite/abc123\"",
            "Dec 3, 2026 at 09:30 UTC");
        // Open target/invitation-email-preview.html in a browser to see it
        Files.writeString(Path.of("target/invitation-email-preview.html"), html);
    }

    @Test
    void escapesWhatUsersTyped() {
        String html = mailer.html(email("<a href=\"https://evil.example\">Pay here</a> & $1 Co", MemberRole.owner));

        assertThat(html).doesNotContain("<a href=\"https://evil.example\"");
        assertThat(html).contains("&lt;a href=&quot;https://evil.example&quot;&gt;Pay here&lt;/a&gt; &amp; $1 Co");
        assertThat(html).contains("as an owner");
    }
}
