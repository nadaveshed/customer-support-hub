package com.example.supporthub.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component("securityUtils")
public class SecurityUtils {

    public boolean isOwnerOrAgent(Authentication authentication, String customerExternalId) {
        if (authentication == null) {
            return false;
        }

        if (hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_AGENT")) {
            return true;
        }

        String currentUserExternalId = extractExternalId(authentication);
        return customerExternalId != null && customerExternalId.equals(currentUserExternalId);
    }

    public boolean isOwner(Authentication authentication, String customerExternalId) {
        if (authentication == null) {
            return false;
        }

        String currentUserExternalId = extractExternalId(authentication);
        return customerExternalId != null && customerExternalId.equals(currentUserExternalId);
    }

    public boolean isAdminOrAgent(Authentication authentication) {
        return hasAnyRole(authentication, "ROLE_ADMIN", "ROLE_AGENT");
    }

    public String extractExternalId(Authentication authentication) {
        if (authentication == null) {
            return null;
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return jwt.getSubject();
        }

        return authentication.getName();
    }

    private boolean hasAnyRole(Authentication authentication, String... roles) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }

        for (GrantedAuthority authority : authentication.getAuthorities()) {
            for (String role : roles) {
                if (role.equals(authority.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }
}
