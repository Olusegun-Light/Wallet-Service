package com.olusegunlight.wallet.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;

public record Requester(String email, boolean staff) {

    private static final Set<String> STAFF_AUTHORITIES = Set.of("ROLE_OPS", "ROLE_ADMIN");

    public static Requester from(Authentication authentication) {
        boolean staff = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(STAFF_AUTHORITIES::contains);
        return new Requester(authentication.getName(), staff);
    }
}
