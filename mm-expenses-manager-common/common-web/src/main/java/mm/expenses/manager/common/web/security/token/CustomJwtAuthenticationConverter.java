package mm.expenses.manager.common.web.security.token;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.common.utils.security.UserSimpleInterface;
import mm.expenses.manager.common.web.config.SecurityRequestConfig;
import mm.expenses.manager.common.web.exception.security.ApiUnauthorizedException;
import mm.expenses.manager.common.web.exception.security.SecurityExceptionMessage;
import mm.expenses.manager.common.web.exception.security.UnknownGrantedAuthorityException;
import mm.expenses.manager.common.web.security.SecurityContext;
import mm.expenses.manager.common.web.security.token.permissions.DecryptPermissionsFromToken;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Converter of JWT token to {@link SecurityContext} with expected additional information used
 * in context of HTTP request.
 * Besides basic information about the user like user id from the Keycloak also fetch
 * user id from the internal database with available permissions and other settings that can be
 * used later in specific use cases.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = SecurityRequestConfig.SECURITY_ENABLED_PROPERTY_PATH, havingValue = "true")
public final class CustomJwtAuthenticationConverter implements Converter<Jwt, SecurityContext> {

    private static final String USER_ID_IN_TOKEN_PROPERTY_NAME = "user_internal_id";

    private final JwtGrantedAuthoritiesConverter defaultAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
    private final UserSimpleInterface<?> userRepository;
    private final HttpServletRequest httpServletRequest;
    private final DecryptPermissionsFromToken decryptor;

    public CustomJwtAuthenticationConverter(final UserSimpleInterface<?> userRepository, final HttpServletRequest httpServletRequest, final DecryptPermissionsFromToken decryptor) {
        this.userRepository = userRepository;
        this.httpServletRequest = httpServletRequest;
        this.decryptor = decryptor;
    }

    @Override
    public SecurityContext convert(final Jwt jwt) {
        // get default authorities from JWT
        final var authorities = new HashSet<>(defaultAuthoritiesConverter.convert(jwt));

        final var headers = extractRequestHeaders();
        final var parameters = extractRequestParameters();

        // get user ID from Keycloak and map it to UUID
        final var userIdFromKeycloak = jwt.getSubject();
        final var userIdFromKeycloakUUID = UUID.fromString(userIdFromKeycloak);

        // find specific user in internal database by the Keycloak user id and map the internal user ID
        final var userOpt = userRepository.findByKeycloakId(userIdFromKeycloakUUID);
        final var userId = userOpt.map(UserSimpleInterface.SimpleUser::getId).orElse(null);

        final var permissions = new HashSet<Permission>();
        userOpt.ifPresent(user -> {
            mapAuthorities(jwt, user, authorities, permissions);

            // after mapping permissions from token additionally validate if permissions from token are exactly the same
            // as in database. Values are important but not the ordering, so permissions can be in different order
            // but still must be exactly the same in both cases, also user id from database and token must be equal.
            verifyIfUserIdFromTokenIsEqualToDatabase(jwt, userId);
            verifyIfUserPermissionsFromTokenAreEqualToDatabase(user, userId, permissions);
        });

        return SecurityContext.context(authorities, jwt, userIdFromKeycloakUUID, userId, headers, parameters, permissions);
    }

    /**
     * Updates the authorities list with additional permissions owned by the current user.
     */
    private void mapAuthorities(final Jwt jwt, final UserSimpleInterface.SimpleUser user, final Set<GrantedAuthority> authorities, final Set<Permission> permissions) {
        final var permissionsFromToken = decryptor.decrypt(jwt);
        permissionsFromToken.values()
                .stream()
                .flatMap(Collection::stream)
                .forEach(permission -> {
                    if (Objects.nonNull(permission)) {
                        try {
                            final var authority = new CustomGrantedAuthority(permission);

                            authorities.add(authority);
                            permissions.add(authority.getPermission());
                        } catch (final UnknownGrantedAuthorityException exception) {
                            // when permission is unknown that means some permission is present in database or token
                            // but is not present in the core application (Permission enum). In such case have to log
                            // this situation and skip processing for this specific permission
                            log.warn("User: {} have unknown permission in database/token: {}. Full token: {}", user.getId(), exception.getPermission(), jwt.getTokenValue(), exception);
                        }
                    }
                });
    }

    /**
     * Verifies if userId is the same on database and JWT token
     */
    private void verifyIfUserIdFromTokenIsEqualToDatabase(final Jwt jwt, final UUID userId) {
        final var userIdFromToken = String.valueOf(jwt.getClaims().getOrDefault(USER_ID_IN_TOKEN_PROPERTY_NAME, ""));
        if (!Strings.CS.equals(Objects.nonNull(userId) ? userId.toString() : null, userIdFromToken)) {
            log.error("User ID is different between JWT token and database for userId: {}, userIdFromToken: {}", userId, userIdFromToken);
            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT);
        }
    }

    /**
     * Verifies if permissions are the same on database and JWT token
     */
    private void verifyIfUserPermissionsFromTokenAreEqualToDatabase(final UserSimpleInterface.SimpleUser user, final UUID userId, final HashSet<Permission> permissions) {
        final var userPermissionsFromDB = user.getPermissions()
                .values()
                .stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toSet());

        final var userPermissionsFromToken = permissions.stream()
                .map(Permission::getPermission)
                .collect(Collectors.toSet());

        final var permissionsAreEqual = areEqual(userPermissionsFromDB, userPermissionsFromToken);
        if (!permissionsAreEqual) {
            log.error("Permissions are different between JWT token and database for userId: {}", userId);

            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT);
        }
    }

    /**
     * Returns true if both Sets are equal - both contain exactly the same values, have the same size.
     * The ordering does not matter here, only all values must be present in both Sets.
     */
    private boolean areEqual(final Set<String> first, final Set<String> second) {
        if (first == second) {
            return true;
        }
        if (Objects.isNull(first) || Objects.isNull(second)) {
            return false;
        }
        if (first.size() != second.size()) {
            return false;
        }
        return first.equals(second);
    }

    /**
     * Extract all available headers in the current request otherwise return empty map if there are no headers.
     */
    private HashMap<String, Object> extractRequestHeaders() {
        final var headers = new HashMap<String, Object>();

        final var headerNames = httpServletRequest.getHeaderNames();
        if (Objects.nonNull(headerNames)) {
            while (headerNames.hasMoreElements()) {
                final var name = headerNames.nextElement();
                final var value = httpServletRequest.getHeader(name);

                headers.put(name, value);
            }
        }
        return headers;
    }

    /**
     * Extract all available parameters in the current request
     */
    private Map<String, String[]> extractRequestParameters() {
        final var parameters = new HashMap<String, String[]>();

        final var requestParameters = httpServletRequest.getParameterMap();
        if (MapUtils.isNotEmpty(requestParameters)) {
            parameters.putAll(requestParameters);
        }
        return parameters;
    }

}
