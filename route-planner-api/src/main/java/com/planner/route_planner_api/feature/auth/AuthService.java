package com.planner.route_planner_api.feature.auth;

import java.time.Instant;

import com.planner.route_planner_api.feature.auth.token.JwtProperties;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.planner.route_planner_api.common.error.BadCredentialException;
import com.planner.route_planner_api.common.error.ConflictException;
import com.planner.route_planner_api.common.error.ResourceNotFoundException;
import com.planner.route_planner_api.common.error.TooManyRequestsException;
import com.planner.route_planner_api.feature.auth.login.dto.LoginResponse;
import com.planner.route_planner_api.feature.auth.me.dto.MeResponse;
import com.planner.route_planner_api.feature.auth.login.dto.LoginRequest;
import com.planner.route_planner_api.feature.auth.register.dto.RegisterRequest;
import com.planner.route_planner_api.feature.auth.register.dto.RegisterResponse;
import com.planner.route_planner_api.feature.auth.token.JwtService;
import com.planner.route_planner_api.feature.auth.token.RefreshTokenService;
import com.planner.route_planner_api.rate_limit.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final JwtProperties jwtProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final RateLimiter rateLimiter;
    private final String dummyHash; 
    private final String termsVersion;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder, 
        JwtService jwtService, 
        RefreshTokenService refreshTokenService, JwtProperties jwtProperties,
        RateLimiter rateLimiter,
        @Value("${legal.terms-version}") String termsVersion
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.jwtProperties = jwtProperties;
        this.rateLimiter = rateLimiter;
        this.termsVersion = termsVersion;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");

    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        // 1. Normalize, so "Khoi@Mail.com " and "khoi@mail.com" are treated as the same account
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        // 2. Friendly duplicate check
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }

        // 3. Hash the password: the raw password is never stored anywhere
        String passwordHash = passwordEncoder.encode(request.password());

        User user = new User(email, passwordHash, request.fullname().trim(), request.phone());
        // The version comes from our config, not the request: the client only says yes
        user.acceptTerms(termsVersion, Instant.now());

        return RegisterResponse.from(userRepository.save(user));
    }

    @Transactional 
    public LoginResponse login(LoginRequest request){
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        long wait = rateLimiter.rateAllow("rl:login:" + email, 60, 5);
        if (wait > 0) throw new TooManyRequestsException(wait);

        
        User user = userRepository.findByEmail(email).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        
        if (!passwordEncoder.matches(request.password(), hash)){
            throw new BadCredentialException("Invalid credential");
        }

        // Generate access token and refresh token
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshTokenService.issue(user);

        return LoginResponse.returnToken(accessToken, refreshToken, "Bearer", jwtProperties.accessTokenTtl().toSeconds());

    }

    public MeResponse getCurrentUser(Long userId) {
        // The token can outlive the account (e.g. user deleted 5 minutes ago), so look it up
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        return MeResponse.from(user);
    }

    @Transactional
    public void logout(String refreshToken){
        refreshTokenService.revoke(refreshToken);
    }
    public LoginResponse refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        String accessToken = jwtService.generateAccessToken(rotation.user());
        return LoginResponse.returnToken(accessToken, rotation.refreshToken(), "Bearer", jwtProperties.accessTokenTtl().toSeconds());
    }
}
