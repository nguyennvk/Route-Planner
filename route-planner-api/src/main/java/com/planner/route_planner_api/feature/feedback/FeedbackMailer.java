package com.planner.route_planner_api.feature.feedback;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.planner.route_planner_api.common.mail.EmailTemplate;
import com.planner.route_planner_api.common.mail.EmailTemplate.Html;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

// Sends one feedback entry to the owner over SMTP with Jakarta Mail, as plain text plus an HTML version
// (templates/feedback-email.html). Everything a visitor typed is escaped, so it can't turn into markup in the inbox
@Component
public class FeedbackMailer {
    private static final Logger log = LoggerFactory.getLogger(FeedbackMailer.class);
    private static final DateTimeFormatter SENT = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm 'UTC'", Locale.ENGLISH);
    private static final int PREVIEW_LENGTH = 110;

    private final FeedbackMailProperties props;
    private final EmailTemplate template = EmailTemplate.load("templates/feedback-email.html");

    public FeedbackMailer(FeedbackMailProperties props) {
        this.props = props;
    }

    // true when it went out. Never throws: a mail problem mustn't lose the feedback or fail the request
    public boolean send(Feedback feedback) {
        if (!props.configured()) {
            log.info("Feedback {} saved; emailing is off (set FEEDBACK_TO and FEEDBACK_SMTP_* to turn it on)", feedback.getId());
            return false;
        }
        try {
            MimeMessage message = new MimeMessage(session());
            message.setFrom(new InternetAddress(props.from() == null || props.from().isBlank() ? props.username() : props.from()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(props.to()));
            // Reply goes straight to the person, when they left an email
            if (feedback.getEmail() != null && !feedback.getEmail().isBlank()) {
                message.setReplyTo(InternetAddress.parse(feedback.getEmail()));
            }
            message.setSubject("Route Scheduler feedback #" + feedback.getId() + ": " + feedback.getPriceBand().label(), "UTF-8");
            message.setContent(EmailTemplate.textAndHtml(plainText(feedback), html(feedback)));
            Transport.send(message);
            return true;
        } catch (MessagingException ex) {
            log.warn("Couldn't email feedback {}; it's saved in the feedback table", feedback.getId(), ex);
            return false;
        }
    }

    private Session session() {
        Properties smtp = new Properties();
        smtp.put("mail.smtp.host", props.host());
        smtp.put("mail.smtp.port", String.valueOf(props.port()));
        smtp.put("mail.smtp.auth", "true");
        smtp.put("mail.smtp.starttls.enable", "true");
        smtp.put("mail.smtp.starttls.required", "true");
        smtp.put("mail.smtp.connectiontimeout", "10000");
        smtp.put("mail.smtp.timeout", "10000");
        return Session.getInstance(smtp, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(props.username(), props.password());
            }
        });
    }

    private static String plainText(Feedback feedback) {
        return """
            New feedback from the Route Scheduler website.

            Name: %s
            Email: %s
            Would pay: %s
            Exact amount: %s
            Sent: %s

            Message:
            %s
            """.formatted(
                orDash(feedback.getName()),
                orDash(feedback.getEmail()),
                feedback.getPriceBand().label(),
                amount(feedback),
                SENT.format(feedback.getCreatedAt().atOffset(ZoneOffset.UTC)),
                feedback.getMessage());
    }

    String html(Feedback feedback) {
        String name = feedback.getName();
        String email = feedback.getEmail();
        boolean hasEmail = email != null && !email.isBlank();
        String message = feedback.getMessage();

        return template.render(Map.of(
            "id", String.valueOf(feedback.getId()),
            "headline", name == null || name.isBlank() ? "Someone sent feedback" : name + " sent feedback",
            "preview", message.length() > PREVIEW_LENGTH ? message.substring(0, PREVIEW_LENGTH).strip() + "…" : message,
            "message", EmailTemplate.multiline(message),
            "name", orDash(name),
            // A mailto link, built from the escaped address: the only markup made from what the visitor typed
            "emailCell", hasEmail
                ? new Html("<a href=\"mailto:" + EmailTemplate.escape(email) + "\" style=\"color:#00593f;\">" + EmailTemplate.escape(email) + "</a>")
                : new Html("<span style=\"color:#55645e;\">Not given</span>"),
            "priceBand", feedback.getPriceBand().label(),
            "amount", amount(feedback),
            "sentAt", SENT.format(feedback.getCreatedAt().atOffset(ZoneOffset.UTC)),
            "replyHint", hasEmail
                ? "Reply to this email to answer them: it goes straight to " + email + "."
                : "They didn't leave an email, so there's no way to reply."));
    }

    private static String amount(Feedback feedback) {
        return feedback.getPriceAmount() == null ? "Not given" : "$" + feedback.getPriceAmount().toPlainString() + " a month";
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
