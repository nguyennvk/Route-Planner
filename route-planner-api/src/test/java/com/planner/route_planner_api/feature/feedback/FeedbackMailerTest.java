package com.planner.route_planner_api.feature.feedback;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

// Plain unit test, no Spring context: it only renders the HTML, nothing is sent
class FeedbackMailerTest {

    private final FeedbackMailer mailer = new FeedbackMailer(new FeedbackMailProperties(null, null, null, 587, null, null));

    private static Feedback feedback(String name, String email, String message, BigDecimal amount) {
        Feedback feedback = new Feedback(name, email, message, PriceBand.from_10_to_20, amount);
        ReflectionTestUtils.setField(feedback, "id", 42L);      // set by the database normally
        return feedback;
    }

    @Test
    void rendersTheFeedbackWithItsLineBreaks() throws Exception {
        String html = mailer.html(feedback("Linh", "linh@example.com",
            "Love the route map!\nCould drivers see the customer's phone number?\n\nThanks", new BigDecimal("15")));

        assertThat(html).doesNotContain("{{");
        assertThat(html).contains("Linh sent feedback", "#42", "$10 to $20 a month", "$15 a month",
            "href=\"mailto:linh@example.com\"", "Love the route map!<br>\nCould drivers see the customer&#39;s phone number?<br>\n<br>\nThanks");
        // Open target/feedback-email-preview.html in a browser to see it
        Files.writeString(Path.of("target/feedback-email-preview.html"), html);
    }

    @Test
    void escapesEverythingTheVisitorTyped() {
        String html = mailer.html(feedback("<b>Boss</b>", "a\"onmouseover=\"x@example.com",
            "<script>alert(1)</script><a href=\"https://evil.example\">Claim refund</a>", null));

        assertThat(html).doesNotContain("<script>", "<b>Boss</b>", "<a href=\"https://evil.example\"", "\"onmouseover=\"");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;", "&lt;b&gt;Boss&lt;/b&gt; sent feedback");
    }

    @Test
    void saysSoWhenThereIsNoNameOrEmail() {
        String html = mailer.html(feedback(null, null, "Short one", null));

        assertThat(html).contains("Someone sent feedback", "Not given", "no way to reply");
        assertThat(html).doesNotContain("mailto:");
    }
}
