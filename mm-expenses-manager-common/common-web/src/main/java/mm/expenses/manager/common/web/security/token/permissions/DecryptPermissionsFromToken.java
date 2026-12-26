package mm.expenses.manager.common.web.security.token.permissions;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Map;
import java.util.Set;

/**
 * Interface represents permissions decryption from then JWT token.
 */
public interface DecryptPermissionsFromToken {

    /**
     * Decrypts passed JWT token directly to Map<String, Set<String>> permissions format used in application
     */
    Map<String, Set<String>> decrypt(final Jwt jwt);

}
