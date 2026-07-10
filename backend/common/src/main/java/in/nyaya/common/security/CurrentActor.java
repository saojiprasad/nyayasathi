package in.nyaya.common.security;

import in.nyaya.common.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record CurrentActor(UUID userId, UUID tenantId, Set<String> roles) {
    public static CurrentActor from(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required");
        }
        try {
            var userId = UUID.fromString(jwt.getSubject());
            var tenant = jwt.getClaimAsString("tenant_id");
            var roles = jwt.getClaimAsStringList("roles");
            return new CurrentActor(userId, tenant == null ? userId : UUID.fromString(tenant),
                    roles == null ? Set.of() : roles.stream().collect(Collectors.toUnmodifiableSet()));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid-token", "Token identity is invalid");
        }
    }

    public boolean hasRole(String role) { return roles.contains(role); }
}
