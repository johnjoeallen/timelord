package com.timelord.controller.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param adminPassword      if set, used as the initial password of the first admin instead of a
 *                           generated one (not forced to change). Only read when an admin is created
 *                           or reset.
 * @param resetAdminPassword when true, the admin's password is regenerated (or set to
 *                           {@code adminPassword}) at startup — the recovery path for a lost password.
 *                           Remove the flag again afterwards.
 */
@ConfigurationProperties(prefix = "timelord.security")
public record SecurityProperties(
        String adminPassword,
        boolean resetAdminPassword
) {

    public boolean hasAdminPassword() {
        return adminPassword != null && !adminPassword.isBlank();
    }
}
