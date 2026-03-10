package com.safralogic.backend.shared.config.security.filter;

import io.github.bucket4j.Bucket;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Filtro de Rate Limiting baseado em IP para proteção contra abuso e controle
 * de custos de IA.
 * Utiliza a biblioteca Bucket4j com armazenamento em memória, separando limites
 * por criticidade técnica e financeira.
 */
@Slf4j
@Component
public class RateLimitingFilter implements Filter {

    private final Map<String, Bucket> authBuckets = new ConcurrentHashMap<>();
    private final Map<String, Bucket> aiBuckets = new ConcurrentHashMap<>();
    private final Map<String, Bucket> generalBuckets = new ConcurrentHashMap<>();

    // Limites Padrão Corporativo Profissional (Requisições por Minuto)
    private static final int AUTH_LIMIT = 10; // Para prevenir Bruteforce e Credential Stuffing no /login
    private static final int AI_LIMIT = 15; // Para controlar custos altos com chamadas aos modelos (LLMs)
    private static final int GENERAL_LIMIT = 300; // API Limite comum (permite fluxo de navegação e componentes
                                                  // dashboard sem erro p/ o usuário)

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();
        String clientIp = getClientIp(httpRequest);

        Bucket bucket;
        if (isAuthPath(path)) {
            bucket = authBuckets.computeIfAbsent(clientIp, k -> createNewBucket(AUTH_LIMIT));
        } else if (isAiPath(path)) {
            bucket = aiBuckets.computeIfAbsent(clientIp, k -> createNewBucket(AI_LIMIT));
        } else {
            bucket = generalBuckets.computeIfAbsent(clientIp, k -> createNewBucket(GENERAL_LIMIT));
        }

        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            log.warn("Rate limit excedido para IP: {} no caminho: {}", clientIp, path);
            httpResponse.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            httpResponse.setContentType("application/json;charset=UTF-8");
            httpResponse.getWriter().write(
                    "{\"error\": \"RATE_LIMIT_EXCEEDED\", \"message\": \"Muitas requisições efetuadas. Tente novamente aguardando alguns segundos.\"}");
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private boolean isAuthPath(String path) {
        return path != null && (path.contains("/v1/auth") || path.contains("/v1/users"));
    }

    private boolean isAiPath(String path) {
        return path != null && (path.contains("/v1/agent") || path.contains("/v1/ai"));
    }

    private Bucket createNewBucket(int limit) {
        return Bucket.builder()
                .addLimit(l -> l.capacity(limit).refillGreedy(limit, Duration.ofMinutes(1)))
                .build();
    }
}
