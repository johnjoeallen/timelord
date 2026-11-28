package com.timelord.controller.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Holds a signed-in user whose password is still the generated one on the change-password page
 * (or, for API calls, answers 403) until they pick a new one.
 */
@Component
public class PasswordChangeFilter extends OncePerRequestFilter {

    static final String CHANGE_PATH = "/account/password";

    private final AppUserRepository users;

    public PasswordChangeFilter(AppUserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getServletPath();
        boolean exempt = path.equals(CHANGE_PATH) || path.equals("/logout");
        if (!exempt && auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                && users.findByUsername(auth.getName()).map(AppUser::isMustChangePassword).orElse(false)) {
            if (path.startsWith("/api/")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Password change required: sign in to the dashboard");
            } else {
                response.sendRedirect(request.getContextPath() + CHANGE_PATH);
            }
            return;
        }
        chain.doFilter(request, response);
    }
}
