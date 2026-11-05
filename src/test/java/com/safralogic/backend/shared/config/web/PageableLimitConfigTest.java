package com.safralogic.backend.shared.config.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class PageableLimitConfigTest {

    @SuppressWarnings("unused")
    private void endpoint(Pageable pageable) {
    }

    private int resolvedSize(String size) throws Exception {
        PageableHandlerMethodArgumentResolver resolver = new PageableHandlerMethodArgumentResolver();
        new PageableLimitConfig().pageableLimitCustomizer().customize(resolver);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("size", size);
        MethodParameter parameter = new MethodParameter(
                getClass().getDeclaredMethod("endpoint", Pageable.class), 0);

        return resolver.resolveArgument(parameter, null, new ServletWebRequest(request), null).getPageSize();
    }

    @Test
    void should_CapThePageSize_When_ClientAsksForMore() throws Exception {
        assertThat(resolvedSize("5000")).isEqualTo(PageableLimitConfig.MAX_PAGE_SIZE);
    }

    @Test
    void should_KeepTheBiggestListInUse_When_ClientAsksForIt() throws Exception {
        assertThat(resolvedSize("1000")).isEqualTo(1000);
    }
}
