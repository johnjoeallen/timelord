package com.timelord.controller.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A person who can sign in to the dashboard and admin API. */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(nullable = false)
    private boolean enabled = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(nullable = false)
    private boolean admin;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AppUser() {
        // JPA
    }

    public AppUser(String username, String passwordHash, boolean mustChangePassword) {
        this(username, passwordHash, mustChangePassword, false);
    }

    public AppUser(String username, String passwordHash, boolean mustChangePassword, boolean admin) {
        this.admin = admin;
        this.id = UUID.randomUUID();
        this.username = username;
        this.passwordHash = passwordHash;
        this.mustChangePassword = mustChangePassword;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    /** A registration request: no password, cannot sign in until approved. */
    public static AppUser pending(String username) {
        AppUser user = new AppUser(username, null, false);
        user.status = UserStatus.PENDING;
        return user;
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public UserStatus getStatus() {
        return status;
    }

    public boolean isAdmin() {
        return admin;
    }

    public boolean isPending() {
        return status == UserStatus.PENDING;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Approving sets the first (generated) password and makes the account live. */
    public void approve(String passwordHash) {
        this.status = UserStatus.ACTIVE;
        setPassword(passwordHash, true);
    }

    public void setPassword(String passwordHash, boolean mustChangePassword) {
        this.passwordHash = passwordHash;
        this.mustChangePassword = mustChangePassword;
        this.updatedAt = Instant.now();
    }
}
