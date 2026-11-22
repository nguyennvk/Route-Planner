package com.planner.route_planner_api.feature.feedback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.autoconfigure.WebMvcProperties.Async;
import org.springframework.stereotype.Service;

import com.planner.route_planner_api.feature.feedback.dto.FeedbackRequest;

// Anyone can send feedback without logging in, so it's guarded against bots and floods before it reaches
// the inbox: a honeypot field, and a few messages per address per 10 minutes
@Service
public class FeedbackService {
    private static final Logger log = LoggerFactory.getLogger(FeedbackService.class);

    private final FeedbackRepository feedbackRepository;
    private final AsyncMailer asyncMailer;

    public FeedbackService(FeedbackRepository feedbackRepository, AsyncMailer asyncMailer) {
        this.feedbackRepository = feedbackRepository;
        this.asyncMailer = asyncMailer;
    }

    // Saved first, then emailed: a mail problem never loses feedback or fails the request
    public void submit(FeedbackRequest request, String senderAddress) {
        if (request.website() != null && !request.website().isBlank()) {
            log.info("Dropped feedback with the honeypot field filled in");
            return;                                       // looks accepted, so the bot doesn't adapt
        }

        Feedback feedback = feedbackRepository.save(new Feedback(
            trimToNull(request.name()), trimToNull(request.email()), request.message().trim(),
            request.priceBand(), request.priceAmount()));
        asyncMailer.notifyOwner(feedback);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
