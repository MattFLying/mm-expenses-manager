package mm.expenses.manager.common.web.security.token.permissions;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import mm.expenses.manager.common.utils.config.ObjectMapperConfig;
import mm.expenses.manager.common.web.exception.security.ApiUnauthorizedException;
import mm.expenses.manager.common.web.exception.security.SecurityExceptionMessage;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.oauth2.jwt.Jwt;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.util.*;

/**
 * Used to decryption of user permissions directly from JWT token claims. It is directly connected with encryption
 * mechanism in the Keycloak SPI, so configuration must be correct.
 */
@Slf4j
final class PermissionsFromTokenDecryptor implements DecryptPermissionsFromToken {

    // Encryption/Decryption algorithm name that must be equal to algorithm used to encode permissions by Keycloak SPI
    private static final String CIPHER_TRANSFORMATION_ALGORITHM = "AES/GCM/NoPadding";

    // Algorithm name for Password-Based Key Derivation Function 2 using HMAC-SHA-256 to securely hash passwords for storage and to derive cryptographic keys (such as AES keys) that must be equal to algorithm used by Keycloak SPI
    private static final String SECRET_KEY_FACTORY_ALGORITHM = "PBKDF2WithHmacSHA256";

    // Length of the GCM authentication tag in bits (128 bits is standard for AES-GCM integrity verification) that must be equal to used value by Keycloak SPI
    private static final int GCM_TAG_LENGTH_BITS = 128;

    // Length of the random initialization vector (IV) in bytes (12 bytes is recommended for AES-GCM) that must be equal to used value by Keycloak SPI
    private static final int IV_LENGTH_BYTES = 12;

    // Length of the random salt in bytes used during PBKDF2 key derivation per encrypted payload that must be equal to used value by Keycloak SPI
    private static final int SALT_LENGTH_BYTES = 16;

    // Target AES key length in bits (256-bit key derived from the shared secret and salt) that must be equal to used value by Keycloak SPI
    private static final int KEY_LENGTH_BITS = 256;

    // Must match the iteration count used when encrypting the claim in the Keycloak SPI
    private static final int PBKDF2_ITERATIONS = 65_536;

    // Secret key the same as used in Keycloak SPI, right now stored in the file ./secrets/token-secret.key - in future has to be moved to Vault or other storage
    private final String secret;

    // Name of the permissions property inside the JWT token
    private final String claimName;

    private final ObjectMapper objectMapper = ObjectMapperConfig.objectMapper();

    /**
     * @param secretKey secret key shared with encryption in Keycloak SPI
     */
    public PermissionsFromTokenDecryptor(final String secretKey, final String claimName) {
        if (StringUtils.isBlank(secretKey)) {
            throw new IllegalArgumentException("Secret key is required and cannot be empty");
        }

        // In case file contains some new lines or spaces just trim it
        this.secret = secretKey.trim();
        this.claimName = claimName;
    }

    @Override
    public Map<String, Set<String>> decrypt(final Jwt jwt) {
        if (Objects.isNull(jwt)) {
            log.error("Passed JWT token is null, permissions decryption is not possible.");
            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT);
        }

        final var permissionsEncrypted = String.valueOf(jwt.getClaims().getOrDefault(claimName, StringUtils.EMPTY));
        if (StringUtils.isBlank(permissionsEncrypted)) {
            log.warn("No permissions to read from token: {}", jwt);
            return Map.of();
        }

        try {
            // decode Base64 permissions and protects against incorrect size
            final var permissionsAsBytes = Base64.getUrlDecoder().decode(permissionsEncrypted);
            final var permissionsLength = permissionsAsBytes.length;
            final var minimumValidLength = SALT_LENGTH_BYTES + IV_LENGTH_BYTES + 1;
            if (permissionsAsBytes.length < minimumValidLength) {
                throw new IllegalArgumentException("Encrypted permissions content is too short in bytes: " + permissionsLength);
            }

            // extract salt, vector and cipher text with GCM tag
            final var salt = Arrays.copyOfRange(permissionsAsBytes, 0, SALT_LENGTH_BYTES);
            final var vector = Arrays.copyOfRange(permissionsAsBytes, SALT_LENGTH_BYTES, SALT_LENGTH_BYTES + IV_LENGTH_BYTES);
            final var cipherTextWithTag = Arrays.copyOfRange(permissionsAsBytes, SALT_LENGTH_BYTES + IV_LENGTH_BYTES, permissionsLength);

            // build SecretKeySpec based on given secret key and extracted salt
            final var secretKeySpec = buildSecretKeySpec(salt);

            // decrypt and verify GCM integrity tag - any modification try will throw AEADBadTagException
            final var cipher = Cipher.getInstance(CIPHER_TRANSFORMATION_ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, vector));
            final var plainJsonAsBytes = cipher.doFinal(cipherTextWithTag);

            // deserialize JSON back into Map<String, Set<String>>
            return objectMapper.readValue(plainJsonAsBytes, new TypeReference<>() {
            });
        } catch (final Exception exception) {
            log.error("Cannot decrypt permissions from JWT token: {}", jwt, exception);
            throw new ApiUnauthorizedException(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT, exception);
        }
    }

    /**
     * Builds SecretKeySpec for 256-bit AES key from the base secret key and salt
     */
    private SecretKeySpec buildSecretKeySpec(final byte[] salt) throws Exception {
        final var spec = new PBEKeySpec(this.secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        final var factory = SecretKeyFactory.getInstance(SECRET_KEY_FACTORY_ALGORITHM);
        final var keyBytes = factory.generateSecret(spec).getEncoded();

        return new SecretKeySpec(keyBytes, "AES");
    }

}
