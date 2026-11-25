package com.planner.route_planner_api.common.mail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.io.ClassPathResource;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;

// An HTML email from src/main/resources/templates, with {{name}} placeholders.
// Every String value is HTML-escaped: names, company names and feedback are typed by users, and unescaped they
// could put their own links or markup into an email that comes from us. Only an Html value goes in as it is.
public final class EmailTemplate {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    private final String path;
    private final String source;

    private EmailTemplate(String path, String source) {
        this.path = path;
        this.source = source;
    }

    // Call it from a constructor: a template missing from the build then fails at startup, not at the first send
    public static EmailTemplate load(String path) {
        try {
            return new EmailTemplate(path, new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new UncheckedIOException("Missing email template " + path, ex);
        }
    }

    // A placeholder with no value throws, so a typo in the template can't reach an inbox as a literal {{typo}}
    public String render(Map<String, ?> values) {
        Matcher matcher = PLACEHOLDER.matcher(source);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            Object value = values.get(matcher.group(1));
            if (value == null) {
                throw new IllegalStateException(path + " uses {{" + matcher.group(1) + "}}, which has no value");
            }
            String html = value instanceof Html trusted ? trusted.value() : escape(value.toString());
            // quoteReplacement: a "$" or "\" in the value is text, not a regex group reference
            matcher.appendReplacement(out, Matcher.quoteReplacement(html));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    // Markup built in Java that goes in unescaped. Only ever wrap text that is already escaped
    public record Html(String value) {}

    // Text with its line breaks kept, e.g. a feedback message: escaped, then each newline becomes <br>
    public static Html multiline(String text) {
        return new Html(escape(text).replace("\r\n", "\n").replace("\n", "<br>\n"));
    }

    public static String escape(String text) {
        return HtmlUtils.htmlEscape(text, "UTF-8");
    }

    // multipart/alternative: the same email twice, plain text first and HTML last. A client shows the last part
    // it can display, so most show the HTML; text-only clients and some spam filters read the plain one
    public static MimeMultipart textAndHtml(String text, String html) throws MessagingException {
        MimeBodyPart textPart = new MimeBodyPart();
        textPart.setText(text, "UTF-8");

        MimeBodyPart htmlPart = new MimeBodyPart();
        htmlPart.setContent(html, "text/html; charset=UTF-8");

        MimeMultipart alternative = new MimeMultipart("alternative");
        alternative.addBodyPart(textPart);
        alternative.addBodyPart(htmlPart);
        return alternative;
    }
}
