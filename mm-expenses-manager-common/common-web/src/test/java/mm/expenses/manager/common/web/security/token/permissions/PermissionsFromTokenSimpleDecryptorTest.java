package mm.expenses.manager.common.web.security.token.permissions;

import com.fasterxml.jackson.core.JsonProcessingException;
import mm.expenses.manager.common.web.exception.security.ApiUnauthorizedException;
import mm.expenses.manager.common.web.exception.security.SecurityExceptionMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionsFromTokenSimpleDecryptorTest {

    private static final String CLAIM_NAME = "access";

    private final PermissionsFromTokenSimpleDecryptor decryptor = new PermissionsFromTokenSimpleDecryptor(CLAIM_NAME);

    @Test
    void shouldThrowApiUnauthorizedException_whenJwtIsNull() {
        assertThatThrownBy(() -> decryptor.decrypt(null))
                .isInstanceOf(ApiUnauthorizedException.class)
                .extracting(ex -> ((ApiUnauthorizedException) ex).getMessage())
                .isEqualTo(SecurityExceptionMessage.UNAUTHORIZED_IN_CONTEXT.getMessage());
    }

    @Test
    void shouldReturnEmptyMap_whenClaimIsMissing() {
        // given
        final var jwt = createJwt(Map.of("sub", "user-123"));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\n\t"})
    void shouldReturnEmptyMap_whenClaimIsBlank(final String blankClaim) {
        // given
        final var jwt = createJwt(Map.of(CLAIM_NAME, blankClaim));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldDecryptValidJsonPermissionsClaim() {
        // given
        final var jsonPermissions = """
                {
                  "finance": ["READ", "WRITE"],
                  "reports": ["EXPORT"]
                }
                """;
        final var jwt = createJwt(Map.of(CLAIM_NAME, jsonPermissions));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of(
                "finance", Set.of("READ", "WRITE"),
                "reports", Set.of("EXPORT")
        ));
    }

    @Test
    void shouldReturnEmptyMapForEmptyJsonObject() {
        // given
        final var jwt = createJwt(Map.of(CLAIM_NAME, "{}"));

        // when
        final var result = decryptor.decrypt(jwt);

        // then
        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-json", "{invalid-json", "[\"READ\"]", "123"})
    void shouldThrowApiUnauthorizedException_whenClaimIsInvalidJson(final String invalidJson) {
        // given
        final var jwt = createJwt(Map.of(CLAIM_NAME, invalidJson));

        // when & then
        assertThatThrownBy(() -> decryptor.decrypt(jwt))
                .isInstanceOf(ApiUnauthorizedException.class)
                .hasCauseInstanceOf(JsonProcessingException.class);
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

}
