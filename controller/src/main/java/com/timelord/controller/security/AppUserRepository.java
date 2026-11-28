package com.timelord.controller.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByUsername(String username);

    long countByStatus(UserStatus status);

    java.util.List<AppUser> findAllByOrderByStatusAscUsernameAsc();
}
