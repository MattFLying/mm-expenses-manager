package mm.expenses.manager.keycloak.token;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.*;

/**
 * Encrypts user permissions from standard format into simple text that must be decoded by reader of the token
 */
@Slf4j
final class PermissionsToTokenEncryptor {

    // Encryption/Decryption algorithm name that must be equal to algorithm used to decode
    private static final String CIPHER_TRANSFORMATION_ALGORITHM = "AES/GCM/NoPadding";

    // Algorithm name for Password-Based Key Derivation Function 2 using HMAC-SHA-256 to securely hash passwords for storage and to derive cryptographic keys (such as AES keys) that must be equal to algorithm used to decode
    private static final String SECRET_KEY_FACTORY_ALGORITHM = "PBKDF2WithHmacSHA256";

    // Length of the GCM authentication tag in bits (128 bits is standard for AES-GCM integrity verification) that must be equal to used value to decode
    private static final int GCM_TAG_LENGTH_BITS = 128;

    // Length of the random initialization vector (IV) in bytes (12 bytes is recommended for AES-GCM) that must be equal to used value to decode
    private static final int IV_LENGTH_BYTES = 12;

    // Length of the random salt in bytes used during PBKDF2 key derivation per encrypted payload that must be equal to used value to decode
    private static final int SALT_LENGTH_BYTES = 16;

    // Target AES key length in bits (256-bit key derived from the shared secret and salt) that must be equal to used value to decode
    private static final int KEY_LENGTH_BITS = 256;

    // Must match the iteration count used when decrypting the claim
    private static final int PBKDF2_ITERATIONS = 65_536;

    private final String secret;
    private final ObjectMapper objectMapper;
    private final SecureRandom random;

    /**
     * @param secretKey secret key shared with decryption outside
     */
    public PermissionsToTokenEncryptor(final String secretKey) {
        if (StringUtils.isBlank(secretKey)) {
            throw new IllegalArgumentException("Secret key is required and cannot be empty");
        }

        // In case file contains some new lines or spaces just trim it
        this.secret = secretKey.trim();
        this.random = new SecureRandom();

        this.objectMapper = new ObjectMapper().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    /**
     * Encrypts permissions from format used in application received from internal account REST API
     * into simple text value(encrypted value).
     */
    public String encrypt(final Map<String, Set<String>> permissions) {
        try {
            // sort permissions deterministically before serializing to JSON
            final var sortedPermissions = toCanonicalMap(permissions);
            final var permissionsAsBytes = objectMapper.writeValueAsBytes(sortedPermissions);

            // generate fresh per-token salt and vector, so identical permission sets produce distinct cipher text
            final var salt = new byte[SALT_LENGTH_BYTES];
            final var vector = new byte[IV_LENGTH_BYTES];
            random.nextBytes(salt);
            random.nextBytes(vector);

            // build SecretKeySpec based on given secret key and generated salt
            final var secretKey = buildSecretKeySpec(salt);

            // encrypt JSON bytes
            final var cipher = Cipher.getInstance(CIPHER_TRANSFORMATION_ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, vector));
            final var plainJsonAsBytes = cipher.doFinal(permissionsAsBytes);

            // concatenate salt, vector and GCM tag into one byte buffer
            final var encodedPermissionsAsBytes = new byte[SALT_LENGTH_BYTES + IV_LENGTH_BYTES + plainJsonAsBytes.length];
            System.arraycopy(salt, 0, encodedPermissionsAsBytes, 0, SALT_LENGTH_BYTES);
            System.arraycopy(vector, 0, encodedPermissionsAsBytes, SALT_LENGTH_BYTES, IV_LENGTH_BYTES);
            System.arraycopy(plainJsonAsBytes, 0, encodedPermissionsAsBytes, SALT_LENGTH_BYTES + IV_LENGTH_BYTES, plainJsonAsBytes.length);

            // encode without padding for safe embedding inside a JWT token claim
            return Base64.getUrlEncoder().withoutPadding().encodeToString(encodedPermissionsAsBytes);
        } catch (final Exception exception) {
            log.error("Cannot encrypt permissions into JWT token. Permissions: {}", permissions, exception);

            throw new IllegalStateException("Failed to encrypt permissions into JWT token claim", exception);
        }
    }

    /**
     * Converts source map into sorted map with sorted values
     */
    private Map<String, Set<String>> toCanonicalMap(final Map<String, Set<String>> source) {
        final var sorted = new TreeMap<String, Set<String>>();
        if (Objects.isNull(source)) {
            return sorted;
        }

        source.forEach((key, values) -> {
            final var sortedValues = new TreeSet<String>();
            if (Objects.nonNull(values)) {
                sortedValues.addAll(values);
            }
            sorted.put(key, sortedValues);
        });

        return sorted;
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