package dev.ledgerly.copilot.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakJwtAuthConverterTest {

    private final KeycloakJwtAuthConverter converter = new KeycloakJwtAuthConverter();

    @Test
    void mapsRealmRolesToSpringAuthorities() {
        Jwt jwt = jwt(Map.of(
                "realm_access", Map.of("roles", List.of("agent", "offline_access", "admin")),
                "preferred_username", "admin"));
        assertThat(converter.extractAuthorities(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_AGENT", "ROLE_ADMIN");
        assertThat(converter.convert(jwt).getName()).isEqualTo("admin");
    }

    @Test
    void ignoresUnknownRoles() {
        Jwt jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("uma_authorization"))));
        assertThat(converter.extractAuthorities(jwt)).isEmpty();
    }

    private Jwt jwt(Map<String, Object> claims) {
        return new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "none"), claims);
    }
}
