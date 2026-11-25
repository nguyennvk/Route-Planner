package com.planner.route_planner_api.feature.companies.invitation;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.planner.route_planner_api.common.mail.EmailTemplate;
import com.planner.route_planner_api.feature.companies.MemberRole;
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
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm 'UTC'", Locale.ENGLISH);

    private final FeedbackMailProperties props;
    private final EmailTemplate template = EmailTemplate.load("templates/invitation-email.html");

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
            message.setContent(EmailTemplate.textAndHtml(plainText(email), html(email)));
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

    private static String plainText(InvitationEmail email) {
        return """
            %s invited you to join %s on Route Scheduler as %s.

            %s

            Accept the invitation (you can log in or create an account there):
            %s

            The link works until %s. If you weren't expecting this, ignore this email.
            """.formatted(
                email.invitedByName(),
                email.companyName(),
                withArticle(email.role()),
                describe(email.role()),
                email.link(),
                DATE.format(email.expiresAt().atOffset(ZoneOffset.UTC)));
    }

    // EmailTemplate escapes each value: the company and inviter names are typed by users
    String html(InvitationEmail email) {
        return template.render(Map.of(
            "companyName", email.companyName(),
            "invitedByName", email.invitedByName(),
            "roleLabel", label(email.role()),
            "roleWithArticle", withArticle(email.role()),
            "roleDescription", describe(email.role()),
            "link", email.link(),
            "expiresAt", DATE.format(email.expiresAt().atOffset(ZoneOffset.UTC))));
    }

    private static String label(MemberRole role) {
        return switch (role) {
            case owner -> "Owner";
            case dispatcher -> "Dispatcher";
            case driver -> "Driver";
        };
    }

    private static String withArticle(MemberRole role) {
        return (role == MemberRole.owner ? "an " : "a ") + label(role).toLowerCase(Locale.ENGLISH);
    }

    private static String describe(MemberRole role) {
        return switch (role) {
            case owner -> "You'll manage the company: orders, vehicles, shifts, the team and its routes.";
            case dispatcher -> "You'll plan the day's delivery routes and send them to the drivers.";
            case driver -> "You'll see the routes sent to you and mark each stop as delivered on your phone.";
        };
    }
}
