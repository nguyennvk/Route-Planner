package com.planner.route_planner_api.feature.companies.invitation;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.planner.route_planner_api.feature.feedback.FeedbackMailProperties;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

// Emails the invitation link. Uses the same SMTP account as feedback (feedback.mail.* in application.properties)
@Component
public class InvitationMailer {
    private static final Logger log = LoggerFactory.getLogger(InvitationMailer.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'");

    private final FeedbackMailProperties props;

    public InvitationMailer(FeedbackMailProperties props) {
        this.props = props;
    }

    // AFTER_COMMIT: only once the invitation row is saved, so the link never points at a rolled-back invitation.
    // @Async: the owner doesn't wait for the SMTP server. Never throws; the owner can press Resend
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(InvitationEmail email) {
        log.info("Emailing....");
        if (!props.canSend()) {
            // Local development without SMTP: the link is still usable from the log. Never leave mail off in
            // production, because then the secret link ends up in the logs
            log.warn("Emailing is off (set FEEDBACK_SMTP_*). Invitation link for {}: {}", email.to(), email.link());
            return;
        }
        try {
            MimeMessage message = new MimeMessage(session());
            message.setFrom(new InternetAddress(props.sender()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(email.to()));
            message.setSubject("Join " + email.companyName() + " on Route Scheduler", "UTF-8");
            message.setText(body(email), "UTF-8");    // plain text: the company name can't become HTML
            Transport.send(message);
        } catch (MessagingException ex) {
            log.warn("Couldn't email the invitation to {}", email.to(), ex);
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

    private static String body(InvitationEmail email) {
        return """
            %s invited you to join %s on Route Scheduler as a %s.

            Open this link to accept. You can log in or create an account there:
            %s

            The link works until %s. If you weren't expecting this, ignore this email.
            """.formatted(
                email.invitedByName(),
                email.companyName(),
                email.role().name(),
                email.link(),
                DATE.format(email.expiresAt().atOffset(ZoneOffset.UTC)));
    }
}
