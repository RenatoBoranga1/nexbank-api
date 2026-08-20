package com.renatoboranga.nexbank.auth;

import com.renatoboranga.nexbank.config.AdminBootstrapProperties;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminBootstrapProperties properties;
    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(
            AdminBootstrapProperties properties,
            UserAccountRepository repository,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean hasEmail = StringUtils.hasText(properties.adminEmail());
        boolean hasPassword = StringUtils.hasText(properties.adminPassword());
        if (!hasEmail && !hasPassword) return;
        if (!hasEmail || !hasPassword) {
            throw new IllegalStateException("ADMIN_EMAIL and ADMIN_PASSWORD must be provided together");
        }
        if (properties.adminPassword().length() < 12 || properties.adminPassword().length() > 72) {
            throw new IllegalStateException("ADMIN_PASSWORD must contain between 12 and 72 characters");
        }
        String email = properties.adminEmail().trim().toLowerCase(Locale.ROOT);
        UserAccount existing = repository.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null && existing.getRole() != Role.ADMIN) {
            throw new IllegalStateException("ADMIN_EMAIL belongs to a non-admin account");
        }
        if (existing != null) return;
        repository.save(new UserAccount(email, passwordEncoder.encode(properties.adminPassword()), Role.ADMIN));
        LOGGER.info("Initial administrative account created from external configuration");
    }
}
