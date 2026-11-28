package com.timelord.controller.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Exposes the signed-in user to templates (the nav bar): {@code currentUser}, {@code isAdmin}, {@code pendingUsers}. */
@ControllerAdvice
public class CurrentUserAdvice {

    private final AppUserRepository users;

    public CurrentUserAdvice(AppUserRepository users) {
        this.users = users;
    }

    private static boolean signedIn(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }

    @ModelAttribute("currentUser")
    public String currentUser(Authentication auth) {
        return signedIn(auth) ? auth.getName() : null;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication auth) {
        return signedIn(auth) && AuthorityUtils.authorityListToSet(auth.getAuthorities()).contains("ROLE_ADMIN");
    }

    @ModelAttribute("pendingUsers")
    public long pendingUsers(Authentication auth) {
        return isAdmin(auth) ? users.countByStatus(UserStatus.PENDING) : 0;
    }
}
