package com.lawfirm.backend.common.security;

import com.lawfirm.backend.user.RoleName;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.Principal;
import java.util.Optional;

/** The authenticated internal user; its name is the user id, which STOMP user destinations also use. */
public record CurrentUser(String id, String email, RoleName role) implements Principal {

    @Override
    public String getName() {
        return id;
    }

    public boolean is(RoleName other) {
        return role == other;
    }

    public static Optional<CurrentUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CurrentUser user ? Optional.of(user) : Optional.empty();
    }

    public static CurrentUser require() {
        return find().orElseThrow(() -> new AuthenticationCredentialsNotFoundException("No authenticated user"));
    }
}
