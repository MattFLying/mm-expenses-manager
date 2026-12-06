package mm.expenses.manager.common.web.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.Generated;
import org.springframework.context.annotation.Bean;

import java.util.Arrays;
import java.util.List;

/**
 * Configuration for Feign Clients to be able to interact with other services internally via
 * defined security rules.
 */
@Generated
public class FeignClientConfig {

    @Bean
    public RequestInterceptor feignClientInterceptors() {
        return new RequestInterceptors(
                new OriginSystemInterceptor()
        );
    }

    /**
     * Composite interceptor class in case if there will be more specific configurations.
     */
    public static class RequestInterceptors implements RequestInterceptor {

        private final List<RequestInterceptor> interceptors;

        public RequestInterceptors(final RequestInterceptor... interceptors) {
            this.interceptors = Arrays.stream(interceptors).toList();
        }

        @Override
        public void apply(final RequestTemplate template) {
            interceptors.forEach(interceptor -> interceptor.apply(template));
        }

    }

    /**
     * Specific interceptor responsible for add origin:system header for internal calls
     * between services.
     */
    public static class OriginSystemInterceptor implements RequestInterceptor {

        @Override
        public void apply(final RequestTemplate template) {
            template.header(SecurityRequestConfig.HEADER_ORIGIN_NAME, SecurityRequestConfig.HEADER_SYSTEM_ORIGIN_VALUE);
        }

    }

}
