package com.planner.route_planner_api.feature.feedback;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component  
public class AsyncMailer {
  private final FeedbackRepository feedbackRepository;
  private final FeedbackMailer mailer;

  public AsyncMailer(FeedbackRepository feedbackRepository, FeedbackMailer mailer) {
      this.feedbackRepository = feedbackRepository;
      this.mailer = mailer;
  }

  @Async
  public void notifyOwner(Feedback feedback) {
      if (mailer.send(feedback)) {
          feedback.markEmailed();
          feedbackRepository.save(feedback);
      }
  }

}
