package com.alaap.security;

import java.security.Principal;
import java.util.UUID;

public record AlaapPrincipal(
        UUID id,
        String username,
        String role,
        String tokenType
) implements Principal {
    public boolean isAdmin() {
        return "ADMIN".equals(tokenType);
    }

    @Override
    public String getName() {
        return id.toString();
    }
}
