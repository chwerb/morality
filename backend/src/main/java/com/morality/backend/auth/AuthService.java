package com.morality.backend.auth;

import com.morality.backend.auth.dto.AuthResponse;
import com.morality.backend.auth.dto.LoginRequest;
import com.morality.backend.auth.dto.RegisterRequest;
import com.morality.backend.auth.dto.UserResponse;
import com.morality.backend.security.JwtService;
import com.morality.backend.user.Role;
import com.morality.backend.user.User;
import com.morality.backend.user.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtService tokens;
    private final String dummyPasswordHash;

    public AuthService(UserRepository users, PasswordEncoder passwords, JwtService tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        // Unknown accounts still perform password verification to reduce timing differences.
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, Role role) {
        if (users.existsByEmail(request.email())) {
            throw duplicateEmail();
        }
        User user = new User(request.email(), request.displayName(), passwords.encode(request.password()), role);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // The unique email constraint also protects concurrent registrations.
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && violation.getConstraintName() != null
                        && violation.getConstraintName().toLowerCase(Locale.ROOT).contains("uk_users_email")) {
                    throw duplicateEmail();
                }
            }
            throw exception;
        }
        return authenticate(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(request.email()).orElse(null);
        boolean matches = passwords.matches(request.password(), user == null ? dummyPasswordHash : user.getPasswordHash());
        if (user == null || !matches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return authenticate(user);
    }

    private AuthResponse authenticate(User user) {
        return new AuthResponse(tokens.issue(user), "Bearer", tokens.getTtlSeconds(), UserResponse.from(user));
    }

    private AuthException duplicateEmail() {
        return new AuthException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Email is already registered");
    }
}
