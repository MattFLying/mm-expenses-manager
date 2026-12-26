package mm.expenses.manager.keycloak;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
public class InternalPropertiesTest {

    private InternalProperties internalProperties;

    @BeforeEach
    public void setUp() {
        internalProperties = new InternalProperties();
    }

    @Test
    public void shouldCleanProperties() {
        // given
        internalProperties.setAccountServiceUrl("http://localhost");
        internalProperties.setOriginHeader("test");
        internalProperties.setKafkaBootstrapServer("kafka:9092");
        internalProperties.setHttpConnectionTimeoutInSeconds(10);
        internalProperties.setTokenSecret("test token secret");

        // when
        internalProperties.clean();

        // then
        assertThat(internalProperties.getAccountServiceUrl()).isNull();
        assertThat(internalProperties.getOriginHeader()).isNull();
        assertThat(internalProperties.getKafkaBootstrapServer()).isNull();
        assertThat(internalProperties.getHttpConnectionTimeoutInSeconds()).isNull();
        assertThat(internalProperties.getTokenSecret()).isNull();
    }

    @Test
    public void shouldReturnDefaultValue_whenEnvironmentVariableIsMissing() {
        // given
        final var nonExistingVariable = "NON_EXISTING_ENV_VAR_12345";
        final var defaultValue = "default-value";

        // when
        final var result = internalProperties.getEnvironmentVariable(nonExistingVariable, defaultValue);

        // then
        assertThat(result).isEqualTo(defaultValue);
    }

    @Test
    void shouldLoadFileContentAsTrimmedText(@TempDir final Path tempDir) throws Exception {
        // given
        final var secretFile = tempDir.resolve("token-secret.key");
        Files.writeString(secretFile, "  sample-secret-value\r\n", StandardCharsets.UTF_8);

        // when
        final var result = internalProperties.loadFileContentAsText(secretFile.toString());

        // then
        assertThat(result).isEqualTo("sample-secret-value");
    }

    @Test
    void shouldThrowIllegalStateException_whenFileDoesNotExist(@TempDir final Path tempDir) {
        // given
        final var missingPath = tempDir.resolve("non-existent.key").toString();

        // when & then
        assertThatThrownBy(() -> internalProperties.loadFileContentAsText(missingPath))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("File does not exist or is not a regular file: " + Path.of(missingPath));
    }

    @Test
    void shouldThrowIllegalStateException_whenPathIsDirectory(@TempDir final Path tempDir) {
        // when & then
        assertThatThrownBy(() -> internalProperties.loadFileContentAsText(tempDir.toString()))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("File does not exist or is not a regular file: " + tempDir);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\n\r\t"})
    void shouldThrowIllegalStateException_whenFileIsBlank(final String blankContent, @TempDir final Path tempDir) throws Exception {
        // given
        final var blankFile = tempDir.resolve("blank.key");
        Files.writeString(blankFile, blankContent, StandardCharsets.UTF_8);

        // when & then
        assertThatThrownBy(() -> internalProperties.loadFileContentAsText(blankFile.toString()))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("File is blank: " + blankFile);
    }

    @Test
    void shouldThrowIllegalStateException_whenFilePathIsNull() {
        assertThatThrownBy(() -> internalProperties.loadFileContentAsText(null))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(NullPointerException.class);
    }

}
