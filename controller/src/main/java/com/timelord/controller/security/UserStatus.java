package com.timelord.controller.security;

public enum UserStatus {
    /** Requested an account; no password yet and cannot sign in until an admin approves. */
    PENDING,
    ACTIVE
}
