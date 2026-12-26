package mm.expenses.manager.keycloak.token;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionsToTokenEncryptorTest {

    private static final String VALID_SECRET = "test-secret-key-for-permissions-encryption";
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int PBKDF2_ITERATIONS = 65_536;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\t"})
    void shouldThrowPermissionsToTokenEncryptor_whenSecretKeyIsBlank(final String invalidSecret) {
        assertThatThrownBy(() -> new PermissionsToTokenEncryptor(invalidSecret))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Secret key is required");
    }

    @Test
    void shouldEncryptAndDecryptPermissionsMap() throws Exception {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);
        final var permissions = Map.of(
                "finance", Set.of("READ", "WRITE"),
                "reports", Set.of("EXPORT")
        );

        // when
        final var encrypted = encryptor.encrypt(permissions);

        // then
        assertThat(encrypted).isNotBlank().doesNotContain("=");

        final var decrypted = decryptWithTestHelper(encrypted, VALID_SECRET);
        assertThat(decrypted).isEqualTo(permissions);
    }

    @Test
    void shouldTrimSecretKeyWhitespace() throws Exception {
        // given
        final var encryptorWithNewlines = new PermissionsToTokenEncryptor("  \n" + VALID_SECRET + "\r\n  ");
        final var permissions = Map.of("account", Set.of("READ"));

        // when
        final var encrypted = encryptorWithNewlines.encrypt(permissions);

        // then
        assertThat(decryptWithTestHelper(encrypted, VALID_SECRET)).isEqualTo(permissions);
    }

    @Test
    void shouldProduceDifferentCiphertextsForSameInput() {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);
        final var permissions = Map.of("finance", Set.of("READ", "APPROVE"));

        // when
        final var first = encryptor.encrypt(permissions);
        final var second = encryptor.encrypt(permissions);

        // then
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldEncryptNullMapAsEmptyMap() throws Exception {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);

        // when
        final var encrypted = encryptor.encrypt(null);

        // then
        final var decrypted = decryptWithTestHelper(encrypted, VALID_SECRET);
        assertThat(decrypted).isEmpty();
    }

    @Test
    void shouldHandleNullActionSetInMap() throws Exception {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);
        final var permissions = new LinkedHashMap<String, Set<String>>();
        permissions.put("finance", null);
        permissions.put("audit", new LinkedHashSet<>(List.of("READ")));

        // when
        final var encrypted = encryptor.encrypt(permissions);

        // then
        final var decrypted = decryptWithTestHelper(encrypted, VALID_SECRET);
        assertThat(decrypted)
                .containsEntry("finance", Set.of())
                .containsEntry("audit", Set.of("READ"));
    }

    @Test
    void shouldFailDecryption_whenCiphertextIsTampered() {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);
        final var encrypted = encryptor.encrypt(Map.of("finance", Set.of("READ")));

        final var decoded = Base64.getUrlDecoder().decode(encrypted);
        decoded[decoded.length - 1] ^= 0x01; // flip last bit inside GCM tag/ciphertext
        final var tampered = Base64.getUrlEncoder().withoutPadding().encodeToString(decoded);

        // when & then
        assertThatThrownBy(() -> decryptWithTestHelper(tampered, VALID_SECRET))
                .isInstanceOf(Exception.class);
    }

    @Test
    void shouldFailDecryptionWithWrongSecret() {
        // given
        final var encryptor = new PermissionsToTokenEncryptor(VALID_SECRET);
        final var encrypted = encryptor.encrypt(Map.of("finance", Set.of("READ")));

        // when & then
        assertThatThrownBy(() -> decryptWithTestHelper(encrypted, "different-secret-key"))
                .isInstanceOf(Exception.class);
    }

    private Map<String, Set<String>> decryptWithTestHelper(String encrypted, String secret) throws Exception {
        final var combined = Base64.getUrlDecoder().decode(encrypted);
        final var salt = Arrays.copyOfRange(combined, 0, SALT_LENGTH_BYTES);
        final var iv = Arrays.copyOfRange(combined, SALT_LENGTH_BYTES, SALT_LENGTH_BYTES + IV_LENGTH_BYTES);
        final var cipherText = Arrays.copyOfRange(combined, SALT_LENGTH_BYTES + IV_LENGTH_BYTES, combined.length);

        final var spec = new PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
        final var keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .getEncoded();
        final var keySpec = new SecretKeySpec(keyBytes, "AES");

        final var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
        final var plainBytes = cipher.doFinal(cipherText);

        return objectMapper.readValue(plainBytes, new TypeReference<>() {
        });
    }

}
