package mm.expenses.manager.common.web.security.token.permissions;

import com.fasterxml.jackson.databind.ObjectMapper;
import mm.expenses.manager.common.utils.config.ObjectMapperConfig;
import mm.expenses.manager.common.web.exception.security.ApiUnauthorizedException;
import mm.expenses.manager.common.web.exception.security.SecurityExceptionMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.Jwt;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionsFromTokenDecryptorTest {

    private static final String VALID_SECRET = "test-secret-key-for-permissions-decryption";
    private static final String CLAIM_NAME = "access";

    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_FACTORY_ALGO = "PBKDF2WithHmacSHA256";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int IV_LENGTH_BYTES = 12;
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int PBKDF2_ITERATIONS = 65_536;

    private final ObjectMapper objectMapper = ObjectMapperConfig.objectMapper();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\r\t"})
    void shouldThrowIllegalArgumentException_whenSecretKeyIsBlank(final String invalidSecret) {
        assertThatThrownBy(() -> new PermissionsFromTokenDecryptor(invalidSecret, CLAIM_NAME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Secret key is required");
    }

    @Test
    void shouldThrowApiUnauthorizedException_whenJwtIsNull() {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(null))
                .isInstanceOf(ApiUnauthorizedException.class)
                .extracting(ex -> ((ApiUnauthorizedException) ex).getMessage())
                .isEqualTo(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT.getMessage());
    }

    @Test
    void shouldReturnEmptyMap_whenClaimIsMissing() {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var jwt = createJwt(Map.of("sub", "user-123"));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\n"})
    void shouldReturnEmptyMap_whenClaimIsBlank(final String blankClaim) {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var jwt = createJwt(Map.of(CLAIM_NAME, blankClaim));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldDecryptValidPermissionsClaim() throws Exception {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var expected = Map.of(
                "finance", Set.of("READ", "WRITE"),
                "reports", Set.of("EXPORT")
        );
        final var encryptedClaim = encryptWithTestHelper(expected, VALID_SECRET);
        final var jwt = createJwt(Map.of(CLAIM_NAME, encryptedClaim));

        // when
        final var actual = decryptor.decrypt(jwt);

        // then
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void shouldTrimSecretKeyWhitespace() throws Exception {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor("  \n" + VALID_SECRET + "\r\n  ", CLAIM_NAME);
        final var expected = Map.of("account", Set.of("READ"));
        final var encryptedClaim = encryptWithTestHelper(expected, VALID_SECRET);
        final var jwt = createJwt(Map.of(CLAIM_NAME, encryptedClaim));

        // when
        final var actual = decryptor.decrypt(jwt);

        // then
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void shouldThrowApiUnauthorizedException_whenPayloadIsTooShort() {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var shortPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[10]);
        final var jwt = createJwt(Map.of(CLAIM_NAME, shortPayload));

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(jwt))
                .isInstanceOf(ApiUnauthorizedException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldThrowApiUnauthorizedException_whenCiphertextIsTampered() throws Exception {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var encryptedClaim = encryptWithTestHelper(Map.of("finance", Set.of("READ")), VALID_SECRET);

        final var decoded = Base64.getUrlDecoder().decode(encryptedClaim);
        decoded[decoded.length - 1] ^= 0x01; // flip last bit inside GCM tag
        final var tamperedClaim = Base64.getUrlEncoder().withoutPadding().encodeToString(decoded);
        final var jwt = createJwt(Map.of(CLAIM_NAME, tamperedClaim));

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(jwt))
                .isInstanceOf(ApiUnauthorizedException.class)
                .hasCauseInstanceOf(javax.crypto.AEADBadTagException.class);
    }

    @Test
    void shouldThrowApiUnauthorizedException_whenSecretMismatch() throws Exception {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor("wrong-secret", CLAIM_NAME);
        final var encryptedClaim = encryptWithTestHelper(Map.of("finance", Set.of("READ")), VALID_SECRET);
        final var jwt = createJwt(Map.of(CLAIM_NAME, encryptedClaim));

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(jwt))
                .isInstanceOf(ApiUnauthorizedException.class)
                .hasCauseInstanceOf(javax.crypto.AEADBadTagException.class);
    }

    @Test
    void shouldThrowApiUnauthorizedException_whenClaimIsInvalidBase64() {
        // given
        final var decryptor = new PermissionsFromTokenDecryptor(VALID_SECRET, CLAIM_NAME);
        final var jwt = createJwt(Map.of(CLAIM_NAME, "not-valid-base64!!!"));

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(jwt))
                .isInstanceOf(ApiUnauthorizedException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    private Jwt createJwt(final Map<String, Object> claims) {
        final var now = Instant.now();
        return Jwt.withTokenValue("mock-token")
                .header("alg", "RS256")
                .claims(existing -> existing.putAll(claims))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
    }

    private String encryptWithTestHelper(final Map<String, Set<String>> permissions, final String secret) throws Exception {
        final var plainBytes = objectMapper.writeValueAsBytes(permissions);

        final var salt = new byte[SALT_LENGTH_BYTES];
        final var iv = new byte[IV_LENGTH_BYTES];
        new java.security.SecureRandom().nextBytes(salt);
        new java.security.SecureRandom().nextBytes(iv);

        final var spec = new PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        final var keyBytes = SecretKeyFactory.getInstance(KEY_FACTORY_ALGO)
                .generateSecret(spec)
                .getEncoded();
        final var keySpec = new SecretKeySpec(keyBytes, "AES");

        final var cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
        final var cipherTextWithTag = cipher.doFinal(plainBytes);

        final var combined = new byte[SALT_LENGTH_BYTES + IV_LENGTH_BYTES + cipherTextWithTag.length];
        System.arraycopy(salt, 0, combined, 0, SALT_LENGTH_BYTES);
        System.arraycopy(iv, 0, combined, SALT_LENGTH_BYTES, IV_LENGTH_BYTES);
        System.arraycopy(cipherTextWithTag, 0, combined, SALT_LENGTH_BYTES + IV_LENGTH_BYTES, cipherTextWithTag.length);

        return Base64.getUrlEncoder().withoutPadding().encodeToString(combined);
    }

}
