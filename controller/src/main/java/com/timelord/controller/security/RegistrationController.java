package com.timelord.controller.security;

import java.util.regex.Pattern;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Public self-registration: a username only, no password; an admin has to approve it. */
@Controller
public class RegistrationController {

    static final int MAX_PENDING = 50;
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");

    private final AppUserRepository users;

    public RegistrationController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping("/register")
    public String form() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username, RedirectAttributes redirect) {
        String name = username.trim();
        if (!USERNAME.matcher(name).matches()) {
            return fail(redirect, "Username must be 3-50 characters: letters, digits, '.', '_' or '-'.");
        }
        if (users.countByStatus(UserStatus.PENDING) >= MAX_PENDING) {
            return fail(redirect, "Too many requests are waiting for approval. Ask an administrator.");
        }
        if (users.findByUsername(name).isPresent()) {
            return fail(redirect, "That username is not available.");
        }
        users.save(AppUser.pending(name));
        redirect.addFlashAttribute("message",
                "Request received. An administrator must approve it; they will give you your password.");
        return "redirect:/login";
    }

    private static String fail(RedirectAttributes redirect, String error) {
        redirect.addFlashAttribute("error", error);
        return "redirect:/register";
    }
}
