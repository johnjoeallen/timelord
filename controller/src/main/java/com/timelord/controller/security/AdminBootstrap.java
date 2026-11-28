package com.timelord.controller.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Makes sure there is always a way in: when no users exist, creates {@code admin} with a generated
 * password and prints it to the console, forcing a change at first login. With
 * {@code TIMELORD_RESET_ADMIN_PASSWORD=true} the admin's password is regenerated the same way.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    static final String ADMIN_USERNAME = "admin";
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final SecurityProperties properties;
    private final PasswordGenerator generator;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder encoder, SecurityProperties properties,
                          PasswordGenerator generator) {
        this.generator = generator;
        this.users = users;
        this.encoder = encoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        AppUser existing = users.findByUsername(ADMIN_USERNAME).orElse(null);
        if (existing == null && users.count() > 0) {
            return; // users exist but none is called admin: nothing to bootstrap
        }
        if (existing != null && !properties.resetAdminPassword()) {
            return;
        }

        boolean configured = properties.hasAdminPassword();
        String password = configured ? properties.adminPassword() : generator.generate();
        String hash = encoder.encode(password);
        if (existing == null) {
            users.save(new AppUser(ADMIN_USERNAME, hash, !configured, true));
        } else {
            existing.setPassword(hash, !configured);
            users.save(existing);
        }

        if (configured) {
            log.info("Admin user '{}' {} with the password from TIMELORD_ADMIN_PASSWORD",
                    ADMIN_USERNAME, existing == null ? "created" : "password reset");
        } else {
            log.warn("""

                    ============================================================
                      TimeLord admin account {}
                        username: {}
                        password: {}
                      You will be asked to change this password at first login.
                    ============================================================
                    """, existing == null ? "created" : "password reset", ADMIN_USERNAME, password);
        }
    }
}
