package com.planner.route_planner_api.config;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.planner.route_planner_api.common.error.TooManyRequestsException;
import com.planner.route_planner_api.rate_limit.RateLimiter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component 
public class RateLimitInterceptor implements HandlerInterceptor{
  private final RateLimiter limiter;
  
  public RateLimitInterceptor(RateLimiter limiter) {
    this.limiter = limiter;
  }

  @Override 
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    String path = request.getRequestURI();
    String key;
    long window;
    int limitPerMinnute;
    if (path.startsWith("/api/v1/track/")) {
      key = "rl:track:" + request.getRemoteAddr();
      limitPerMinnute = 10;
      window = 60;
    } 
    else if (path.startsWith("/api/v1/auth/login")) {
      key = "rl:auth:" + request.getRemoteAddr();
      limitPerMinnute = 10;
      window = 60;
    }
    else if (path.startsWith("/api/v1/demo/solve")) {
      // Anonymous and the most expensive call we have (OSRM + a solve), so the tightest limit
      // 15 per 10 minutes: room for a visitor to try a few variations, not for a script
      key = "rl:demo:" + request.getRemoteAddr();
      limitPerMinnute = 15;
      window = 600;
    }
    else if (path.startsWith("/api/v1/demo/places")) {
      // Each search is a paid Geocodio lookup
      key = "rl:demo-places:" + request.getRemoteAddr();
      limitPerMinnute = 20;
      window = 600;
    }
    else if (path.startsWith("/api/v1/feedback")) {
      key = "rl:feedback:" + request.getRemoteAddr();
      limitPerMinnute = 5;
      window = 600;
    }
    else {
      key = "rl:geo:" + currentUserId();
      limitPerMinnute = 20;
      window = 60;
    }
    long wait = limiter.rateAllow(key, window, limitPerMinnute);
    if (wait > 0) throw new TooManyRequestsException(wait);
    return true;
  }

  public String currentUserId() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

}
