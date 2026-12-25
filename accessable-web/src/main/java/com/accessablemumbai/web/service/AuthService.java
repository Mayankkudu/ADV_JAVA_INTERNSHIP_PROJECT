package com.accessablemumbai.web.service;

import com.accessablemumbai.web.dto.AuthUserResponse;
import com.accessablemumbai.web.dto.LoginRequest;
import com.accessablemumbai.web.dto.RegisterRequest;
import com.accessablemumbai.web.persistence.entity.PreferencesEntity;
import com.accessablemumbai.web.persistence.entity.UserEntity;
import com.accessablemumbai.web.persistence.entity.UserRole;
import com.accessablemumbai.web.persistence.repository.PreferencesRepository;
import com.accessablemumbai.web.persistence.repository.UserRepository;
import com.accessablemumbai.web.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Handles registration, credential verification, and session establishment. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PreferencesRepository preferencesRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthService(
            UserRepository userRepository,
            PreferencesRepository preferencesRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository) {
        this.userRepository = userRepository;
        this.preferencesRepository = preferencesRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @Transactional
    public AuthUserResponse register(
            RegisterRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        UserEntity user = new UserEntity();
        user.setName(request.name().strip());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Role is always assigned server-side on self-registration.
        user.setRole(UserRole.USER);

        UserEntity savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        PreferencesEntity defaultPreferences = new PreferencesEntity();
        defaultPreferences.setUser(savedUser);
        preferencesRepository.save(defaultPreferences);

        AppUserPrincipal principal = AppUserPrincipal.from(savedUser);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities());
        persistSecurityContext(authentication, servletRequest, servletResponse);
        return toResponse(principal);
    }

    public AuthUserResponse login(
            LoginRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        String normalizedEmail = normalizeEmail(request.email());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(normalizedEmail, request.password()));
        } catch (AuthenticationException ex) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        persistSecurityContext(authentication, servletRequest, servletResponse);
        AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();
        return toResponse(principal);
    }

    public void logout(HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        new SecurityContextLogoutHandler().logout(servletRequest, servletResponse, authentication);
    }

    public AuthUserResponse toResponse(AppUserPrincipal principal) {
        return new AuthUserResponse(
                principal.getUserId(),
                principal.getName(),
                principal.getEmail(),
                principal.getRole().name());
    }

    private void persistSecurityContext(
            Authentication authentication,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, servletRequest, servletResponse);
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
