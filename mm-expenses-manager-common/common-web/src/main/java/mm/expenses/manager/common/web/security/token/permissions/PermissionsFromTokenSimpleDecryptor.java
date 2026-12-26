package mm.expenses.manager.common.web.security.token.permissions;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.utils.config.ObjectMapperConfig;
import mm.expenses.manager.common.web.exception.security.ApiUnauthorizedException;
import mm.expenses.manager.common.web.exception.security.SecurityExceptionMessage;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.*;

/**
 * Used to read permissions from token directly from map json value without any security
 */
@Slf4j
final class PermissionsFromTokenSimpleDecryptor implements DecryptPermissionsFromToken {

    private final ObjectMapper objectMapper = ObjectMapperConfig.objectMapper();

    private final String claimName;

    PermissionsFromTokenSimpleDecryptor(final String claimName) {
        this.claimName = claimName;
    }

    @Override
    public Map<String, Set<String>> decrypt(final Jwt jwt) {
        if (Objects.isNull(jwt)) {
            log.error("Passed JWT token is null, permissions decryption is not possible.");
            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT);
        }

        final var permissionsEncrypted = String.valueOf(jwt.getClaims().getOrDefault(claimName, ""));
        if (StringUtils.isBlank(permissionsEncrypted)) {
            log.warn("No permissions to read from token: {}", jwt);
            return Map.of();
        }

        try {
            return objectMapper.readValue(permissionsEncrypted, new TypeReference<>() {
            });
        } catch (final Exception exception) {
            log.error("Cannot decrypt permissions from JWT token: {}", jwt, exception);
            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT, exception);
        }
    }

}
