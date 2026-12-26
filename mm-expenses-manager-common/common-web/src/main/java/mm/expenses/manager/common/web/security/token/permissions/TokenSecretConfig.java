package mm.expenses.manager.common.web.security.token.permissions;

import mm.expenses.manager.common.web.config.SecurityRequestConfig;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Configures decryptor for permissions in JWT token.
 */
@Configuration
public class TokenSecretConfig {

    @Bean
    @ConditionalOnProperty(name = SecurityRequestConfig.SECURITY_ENABLED_PROPERTY_PATH, havingValue = "true")
    public DecryptPermissionsFromToken permissionsFromTokenDecryptor(@Value("${app.configuration.security.token-secret-path}") final String path,
                                                                     @Value("${app.configuration.security.root-secret-directory-name}") final String directoryName,
                                                                     @Value("${app.configuration.security.claim-name}") final String claimName,
                                                                     @Value("${app.configuration.security.allow-parent-search:false}") final Boolean allowParentSearch) {

        return new PermissionsFromTokenDecryptor(resolveAndReadSecret(path, directoryName, allowParentSearch), claimName);
    }

    @Bean
    @ConditionalOnProperty(name = SecurityRequestConfig.SECURITY_ENABLED_PROPERTY_PATH, havingValue = "false", matchIfMissing = true)
    public DecryptPermissionsFromToken permissionsFromTokenWithoutDecryption(@Value("${app.configuration.security.claim-name}") final String claimName) {
        return new PermissionsFromTokenSimpleDecryptor(claimName);
    }

    private String resolveAndReadSecret(final String configuredPath, final String directoryName, final Boolean allowParentSearch) {
        try {
            final var resolvedPath = resolveSecretPath(configuredPath, directoryName, allowParentSearch);

            if (!Files.exists(resolvedPath) || !Files.isRegularFile(resolvedPath)) {
                throw new IllegalStateException("File does not exist or is not a regular file: " + resolvedPath);
            }

            final var secret = Files.readString(resolvedPath, StandardCharsets.UTF_8).trim();
            if (secret.isEmpty()) {
                throw new IllegalStateException("File is blank: " + resolvedPath);
            }

            return secret;
        } catch (final Exception exception) {
            throw new IllegalStateException("Failed to read file: " + configuredPath, exception);
        }
    }

    private Path resolveSecretPath(final String configuredPath, final String directoryName, final Boolean allowParentSearch) {
        // resolve the configured path against the current working directory and remove redundant segments and
        // use the exact configured location when the secret file already exists there but in case if file is not
        // regular file checks if search for upper directories is allowed
        final var direct = Path.of(configuredPath).toAbsolutePath().normalize();
        if (Files.isRegularFile(direct) || !allowParentSearch) {
            return direct;
        }

        // gets filename of the found file from passed path but if file is null
        // just returns it to handle it in proper way
        final var fileName = direct.getFileName();
        if (Objects.isNull(fileName)) {
            return direct;
        }

        // fallback especially for tests executed from nested module directories (e.g. ../app) and
        // check for secret file starting from current directory and walking up to 3 parent levels
        var current = Path.of(StringUtils.EMPTY).toAbsolutePath().normalize();
        for (var level = 0; level < 4 && Objects.nonNull(current); level++) {
            final var candidate = current.resolve(directoryName).resolve(fileName).normalize();
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        return direct;
    }

}
