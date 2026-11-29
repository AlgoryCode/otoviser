package com.otoviser.backend.admin.config;

import com.otoviser.backend.user.model.Role;
import com.otoviser.backend.user.model.User;
import com.otoviser.backend.user.repository.UserRepository;
import com.otoviser.backend.user.service.StaffService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Creates the OtoViser platform admin (admin panel account) from {@code PLATFORM_ADMIN_EMAIL} and
 * {@code PLATFORM_ADMIN_PASSWORD} on start-up, if no account with that e-mail exists yet. An existing account is
 * never changed, so the password can be rotated from the panel's own password change afterwards.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformAdminBootstrap implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.platform-admin.email:}")
    private String email;

    @Value("${app.platform-admin.password:}")
    private String password;

    @Value("${app.platform-admin.full-name:OtoViser Yönetici}")
    private String fullName;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            return;
        }
        String normalized = StaffService.normalizeEmail(email);
        users.findByEmail(normalized).ifPresentOrElse(existing -> {
            if (existing.getRole() != Role.PLATFORM_ADMIN) {
                log.warn("PLATFORM_ADMIN_EMAIL belongs to a {} account; no platform admin was created", existing.getRole());
            }
        }, () -> {
            users.save(User.builder().email(normalized).fullName(fullName).passwordHash(passwordEncoder.encode(password))
                    .role(Role.PLATFORM_ADMIN).build());
            log.info("Platform admin {} created", normalized);
        });
    }
}
