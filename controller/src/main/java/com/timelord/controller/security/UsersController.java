package com.timelord.controller.security;

import java.security.Principal;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Admin-only user management: approve or reject registrations, reset passwords, remove users. */
@Controller
public class UsersController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordGenerator generator;

    public UsersController(AppUserRepository users, PasswordEncoder encoder, PasswordGenerator generator) {
        this.users = users;
        this.encoder = encoder;
        this.generator = generator;
    }

    @GetMapping("/users")
    public String list(Model model) {
        model.addAttribute("users", users.findAllByOrderByStatusAscUsernameAsc());
        return "users";
    }

    @PostMapping("/users/{id}/approve")
    public String approve(@PathVariable UUID id, RedirectAttributes redirect) {
        AppUser user = users.findById(id).orElse(null);
        if (user == null || !user.isPending()) {
            redirect.addFlashAttribute("error", "That request is no longer pending.");
            return "redirect:/users";
        }
        return issuePassword(user, true, redirect);
    }

    @PostMapping("/users/{id}/reset")
    public String reset(@PathVariable UUID id, Principal principal, RedirectAttributes redirect) {
        AppUser user = users.findById(id).orElse(null);
        if (user == null || user.isPending() || user.getUsername().equals(principal.getName())) {
            redirect.addFlashAttribute("error", "Use Change password for your own account.");
            return "redirect:/users";
        }
        return issuePassword(user, false, redirect);
    }

    @PostMapping("/users/{id}/delete")
    public String delete(@PathVariable UUID id, Principal principal, RedirectAttributes redirect) {
        AppUser user = users.findById(id).orElse(null);
        if (user == null) {
            return "redirect:/users";
        }
        if (user.getUsername().equals(principal.getName())) {
            redirect.addFlashAttribute("error", "You cannot remove your own account.");
            return "redirect:/users";
        }
        users.delete(user);
        redirect.addFlashAttribute("message",
                (user.isPending() ? "Rejected " : "Removed ") + user.getUsername() + ".");
        return "redirect:/users";
    }

    private String issuePassword(AppUser user, boolean approving, RedirectAttributes redirect) {
        String password = generator.generate();
        String hash = encoder.encode(password);
        if (approving) {
            user.approve(hash);
        } else {
            user.setPassword(hash, true);
        }
        users.save(user);
        // Shown once, on the next page only; it is not stored anywhere in clear.
        redirect.addFlashAttribute("issuedUser", user.getUsername());
        redirect.addFlashAttribute("issuedPassword", password);
        return "redirect:/users";
    }
}
