package mm.expenses.manager.finance;

import mm.expenses.manager.common.async.AsyncMessageProducer;
import org.junit.ClassRule;
import org.junit.Rule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.rules.SpringClassRule;
import org.springframework.test.context.junit4.rules.SpringMethodRule;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.reset;

@AutoConfigureMockMvc
public class FinanceApplicationTest extends FinanceApplicationSpringTest {

    public static final MediaType DATA_FORMAT_JSON = MediaType.APPLICATION_JSON;

    public static final String DATA_FORMAT_JSON_NAME = DATA_FORMAT_JSON.getSubtype();

    @ClassRule
    public static final SpringClassRule SPRING_CLASS_RULE = new SpringClassRule();

    @Rule
    public final SpringMethodRule springMethodRule = new SpringMethodRule();

    @Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected AsyncMessageProducer asyncProducer;

    @Override
    protected void setupAfterEachTest() {
        reset(asyncProducer);
    }

}
