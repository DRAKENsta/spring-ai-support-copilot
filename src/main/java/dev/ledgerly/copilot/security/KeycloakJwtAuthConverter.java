package dev.ledgerly.copilot.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class KeycloakJwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String principal = jwt.getClaimAsString("preferred_username");
        if (principal == null || principal.isBlank()) {
            principal = jwt.getSubject();
        }
        return new JwtAuthenticationToken(jwt, extractAuthorities(jwt), principal);
    }

    public Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            for (Object role : roles) {
                addRole(authorities, role);
            }
        }
        Object directRoles = jwt.getClaim("roles");
        if (directRoles instanceof Collection<?> roles) {
            for (Object role : roles) {
                addRole(authorities, role);
            }
        }
        return authorities;
    }

    private void addRole(List<GrantedAuthority> authorities, Object role) {
        if (role == null) {
            return;
        }
        String normalized = role.toString().trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("agent") || normalized.equals("admin")) {
            SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + normalized.toUpperCase(Locale.ROOT));
            if (!authorities.contains(authority)) {
                authorities.add(authority);
            }
        }
    }
}
