package com.example.supporthub.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * JWT Authentication Converter
 * 
 * Extracts roles from JWT claims and converts them to Spring Security authorities.
 * Supports both Keycloak realm_access format and standard "roles" claim.
 * 
 * JWT subject (sub) is mapped to customer.externalId in business logic.
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String ROLES_CLAIM = "roles";
    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String RESOURCE_ACCESS_CLAIM = "resource_access";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = extractAuthorities(jwt);
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }

    private Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        Set<String> roles = new HashSet<>();

        // Extract from standard "roles" claim (array of strings)
        List<String> rolesClaim = jwt.getClaimAsStringList(ROLES_CLAIM);
        if (rolesClaim != null) {
            roles.addAll(rolesClaim);
        }

        // Extract from Keycloak realm_access.roles
        Map<String, Object> realmAccess = jwt.getClaim(REALM_ACCESS_CLAIM);
        if (realmAccess != null && realmAccess.containsKey("roles")) {
            @SuppressWarnings("unchecked")
            List<String> realmRoles = (List<String>) realmAccess.get("roles");
            if (realmRoles != null) {
                roles.addAll(realmRoles);
            }
        }

        // Extract from Keycloak resource_access.{client}.roles
        Map<String, Object> resourceAccess = jwt.getClaim(RESOURCE_ACCESS_CLAIM);
        if (resourceAccess != null) {
            for (Object clientAccess : resourceAccess.values()) {
                if (clientAccess instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> clientAccessMap = (Map<String, Object>) clientAccess;
                    Object clientRoles = clientAccessMap.get("roles");
                    if (clientRoles instanceof List) {
                        @SuppressWarnings("unchecked")
                        List<String> clientRolesList = (List<String>) clientRoles;
                        roles.addAll(clientRolesList);
                    }
                }
            }
        }

        // Convert to Spring Security authorities with ROLE_ prefix
        return roles.stream()
                .map(role -> role.toUpperCase())
                .map(role -> role.startsWith("ROLE_") ? role : "ROLE_" + role)
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
    }
}
