package com.safralogic.backend.shared.sync;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** Manda o {@code ETag} nas respostas GET, PUT e PATCH cujo corpo é {@link Versioned}. */
@RestControllerAdvice
public class ETagResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request,
            ServerHttpResponse response) {
        HttpMethod method = request.getMethod();
        boolean readOrUpdate = HttpMethod.GET.equals(method) || HttpMethod.PUT.equals(method)
                || HttpMethod.PATCH.equals(method);
        if (readOrUpdate && body instanceof Versioned versioned
                && !response.getHeaders().containsHeader(HttpHeaders.ETAG)) {
            ETags.of(versioned.createdAt(), versioned.updatedAt())
                    .ifPresent(tag -> response.getHeaders().setETag(tag));
        }
        return body;
    }
}
