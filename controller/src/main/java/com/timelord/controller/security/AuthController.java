package com.timelord.controller.security;

import java.security.Principal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    static final int MIN_PASSWORD_LENGTH = 8;

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AuthController(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/account/password")
    public String passwordForm(Principal principal, Model model) {
        model.addAttribute("forced", users.findByUsername(principal.getName())
                .map(AppUser::isMustChangePassword).orElse(false));
        return "change-password";
    }

    @PostMapping("/account/password")
    public String changePassword(Principal principal,
                                 @RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes redirect) {
        AppUser user = users.findByUsername(principal.getName()).orElseThrow();
        String error = null;
        if (!encoder.matches(currentPassword, user.getPasswordHash())) {
            error = "Current password is incorrect.";
        } else if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            error = "New password must be at least " + MIN_PASSWORD_LENGTH + " characters.";
        } else if (!newPassword.equals(confirmPassword)) {
            error = "New password and confirmation do not match.";
        } else if (newPassword.equals(currentPassword)) {
            error = "New password must differ from the current one.";
        }
        if (error != null) {
            redirect.addFlashAttribute("error", error);
            return "redirect:/account/password";
        }
        user.setPassword(encoder.encode(newPassword), false);
        users.save(user);
        redirect.addFlashAttribute("message", "Password changed.");
        return "redirect:/";
    }
}
