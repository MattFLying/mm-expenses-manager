package mm.expenses.manager.finance;

import mm.expenses.manager.common.async.AsyncMessageProducer;
import mm.expenses.manager.common.utils.security.Permission;
import mm.expenses.manager.common.web.security.CurrentUserProvider;
import mm.expenses.manager.common.web.security.SecurityContext;
import mm.expenses.manager.common.web.security.token.CustomGrantedAuthority;
import mm.expenses.manager.finance.exchangerate.ExchangeRateRepository;
import mm.expenses.manager.finance.exchangerate.trail.ExchangeRateTrailRepository;
import org.junit.ClassRule;
import org.junit.Rule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.rules.SpringClassRule;
import org.springframework.test.context.junit4.rules.SpringMethodRule;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@AutoConfigureMockMvc
public class SecuredFinanceApplicationTest extends FinanceApplicationSpringTest {

    public static final MediaType DATA_FORMAT_JSON = MediaType.APPLICATION_JSON;

    protected static final UUID KEYCLOAK_ID = UUID.randomUUID();
    protected static final UUID USER_ID = UUID.randomUUID();

    @ClassRule
    public static final SpringClassRule SPRING_CLASS_RULE = new SpringClassRule();

    @Rule
    public final SpringMethodRule springMethodRule = new SpringMethodRule();

    protected final Set<Permission> permissions = new HashSet<>();

    @Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected ExchangeRateTrailRepository exchangeRateTrailRepository;

    @MockitoBean
    protected ExchangeRateRepository exchangeRateRepository;

    @MockitoBean
    protected AsyncMessageProducer asyncProducer;

    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    @Override
    protected void setupBeforeEachTest() {
        final var securityContext = SecurityContext.context(
                null, null,
                KEYCLOAK_ID, USER_ID,
                null, null,
                permissions
        );

        when(currentUserProvider.getSecurityContext()).thenReturn(securityContext);
    }

    @Override
    protected void setupAfterEachTest() {
        reset(exchangeRateTrailRepository);
        reset(exchangeRateRepository);
        reset(asyncProducer);
        permissions.clear();
    }

    protected RequestPostProcessor jwtToken() {
        return jwt().authorities(
                new CustomGrantedAuthority(
                        permissions.stream()
                                .findFirst()
                                .orElseThrow()
                                .name()
                )
        );
    }

}
