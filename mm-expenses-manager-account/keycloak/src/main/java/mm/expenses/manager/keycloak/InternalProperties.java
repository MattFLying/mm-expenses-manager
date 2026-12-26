package mm.expenses.manager.keycloak;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Simple representation of environment variables to be used inside Keycloak SPI implementations
 * taken from docker variables.
 */
@Getter
@Setter
@NoArgsConstructor
public class InternalProperties {

    public String tokenSecret;
    public String accountServiceUrl;
    public String originHeader;
    public String kafkaBootstrapServer;
    public Integer httpConnectionTimeoutInSeconds;

    /**
     * Clean up properties.
     */
    public final void clean() {
        setTokenSecret(null);
        setAccountServiceUrl(null);
        setOriginHeader(null);
        setKafkaBootstrapServer(null);
        setHttpConnectionTimeoutInSeconds(null);
    }

    /**
     * Gets environment variable of given name. If such variable does not exist returns expected default value instead.
     */
    public Object getEnvironmentVariable(final String variableName, final Object defaultValueWhenMissing) {
        var value = System.getenv(variableName);
        if (StringUtils.isBlank(value)) {
            return defaultValueWhenMissing;
        }
        return value;
    }

    /**
     * Loads file content from specific path and returns content as a string value.
     */
    public String loadFileContentAsText(final String filePath) {
        try {
            final var path = Path.of(filePath);

            if (!Files.exists(path) || !Files.isRegularFile(path)) {
                throw new IllegalStateException("File does not exist or is not a regular file: " + path);
            }

            final var content = Files.readString(path, StandardCharsets.UTF_8).trim();
            if (content.isEmpty()) {
                throw new IllegalStateException("File is blank: " + path);
            }

            return content;
        } catch (final Exception exception) {
            throw new IllegalStateException("Failed to read file: %s" + filePath, exception);
        }
    }

}
