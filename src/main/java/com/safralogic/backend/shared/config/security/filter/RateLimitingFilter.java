package com.safralogic.backend.shared.config.security.filter;

import com.safralogic.backend.shared.util.RetryAfter;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UrlPathHelper;

import java.io.IOException;
import java.time.Duration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Filtro de Rate Limiting baseado em IP para proteção contra abuso e controle
 * de custos de IA.
 * Utiliza a biblioteca Bucket4j com armazenamento em memória, separando limites
 * por criticidade técnica e financeira.
 *
 * O IP é o de request.getRemoteAddr(), nunca o X-Forwarded-For lido aqui: o cliente escreve o
 * cabeçalho que quiser e, com um IP inventado por requisição, escapava do limite do login. Atrás
 * de proxy, quem reescreve o endereço é o RemoteIpValve do Tomcat (server.forward-headers-strategy
 * =native), e só quando a conexão vem de um proxy confiável (server.tomcat.remoteip.internal-proxies).
 *
 * Os baldes ficam num Caffeine com prazo e teto: um mapa comum guardava um balde para cada IP
 * visto, para sempre. Dez minutos sem uso é bem mais que o minuto de recarga, então quem volta
 * dentro do prazo continua com o saldo que tinha.
 */
@Slf4j
@Component
public class RateLimitingFilter implements Filter {

    private static final Duration IDLE_BUCKET_EXPIRY = Duration.ofMinutes(10);
    private static final long MAX_BUCKETS_PER_LIMIT = 100_000;

    private final Cache<String, Bucket> authBuckets = newBucketCache();
    private final Cache<String, Bucket> aiBuckets = newBucketCache();
    private final Cache<String, Bucket> emailBuckets = newBucketCache();
    private final Cache<String, Bucket> generalBuckets = newBucketCache();

    // Limites Padrão Corporativo Profissional (Requisições por Minuto)
    private static final int AUTH_LIMIT = 10; // Para prevenir Bruteforce e Credential Stuffing no /login
    private static final int AI_LIMIT = 15; // Para controlar custos altos com chamadas aos modelos (LLMs)
    private static final int EMAIL_LIMIT = 5; // Envio de e-mail do relatório, por IP (defesa extra; o limite por usuário, ReportEmailQuotaPort, fica no BucketReportEmailQuotaAdapter)
    private static final int GENERAL_LIMIT = 300; // API Limite comum (permite fluxo de navegação e componentes
                                                  // dashboard sem erro p/ o usuário)

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // Caminho decodificado, o mesmo que o Spring usa para rotear: pelo getRequestURI() cru,
        // "/api/v1/%61uth/login" chegava ao login mas caía no balde geral. Barra, ponto e ";" codificados
        // nem chegam aqui: o StrictHttpFirewall da cadeia de segurança recusa antes.
        String path = UrlPathHelper.defaultInstance.getPathWithinApplication(httpRequest);
        String clientIp = httpRequest.getRemoteAddr();

        Bucket bucket;
        if (isAuthPath(httpRequest.getMethod(), path)) {
            bucket = authBuckets.get(clientIp, k -> createNewBucket(AUTH_LIMIT));
        } else if (isReportEmailSend(path, httpRequest.getMethod())) {
            bucket = emailBuckets.get(clientIp, k -> createNewBucket(EMAIL_LIMIT));
        } else if (isAiPath(path)) {
            bucket = aiBuckets.get(clientIp, k -> createNewBucket(AI_LIMIT));
        } else {
            bucket = generalBuckets.get(clientIp, k -> createNewBucket(GENERAL_LIMIT));
        }

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            chain.doFilter(request, response);
        } else {
            log.warn("Rate limit excedido para IP: {} no caminho: {}", clientIp, path);
            httpResponse.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            httpResponse.setHeader(HttpHeaders.RETRY_AFTER,
                    String.valueOf(RetryAfter.seconds(Duration.ofNanos(probe.getNanosToWaitForRefill()))));
            httpResponse.setContentType("application/json;charset=UTF-8");
            httpResponse.getWriter().write(
                    "{\"error\": \"RATE_LIMIT_EXCEEDED\", \"message\": \"Muitas requisições efetuadas. Tente novamente aguardando alguns segundos.\"}");
        }
    }

    private static Cache<String, Bucket> newBucketCache() {
        return Caffeine.newBuilder()
                .expireAfterAccess(IDLE_BUCKET_EXPIRY)
                .maximumSize(MAX_BUCKETS_PER_LIMIT)
                .build();
    }

    /**
     * O limite de 10/min por IP é do que prova credencial ou token: o login e as rotas de /v1/users que
     * recebem senha ou token de uso único (pedir e confirmar/cancelar a troca de e-mail, definir senha,
     * trocar senha). As leituras de /v1/users (como a consulta da troca pendente) vão ao limite geral: o
     * perfil as repete a cada volta de foco e, no mesmo limite, deixaria a pessoa sem conseguir trocar o e-mail.
     */
    private boolean isAuthPath(String method, String path) {
        if (path == null) {
            return false;
        }
        if (path.contains("/v1/auth")) {
            return true;
        }
        if (!path.contains("/v1/users")) {
            return false;
        }
        boolean post = "POST".equalsIgnoreCase(method);
        return (post && (path.endsWith("/email-change") || path.endsWith("/email-change/confirm")
                || path.endsWith("/email-change/cancel")))
                || ("PUT".equalsIgnoreCase(method) && path.endsWith("/set-password"))
                || ("PATCH".equalsIgnoreCase(method) && path.endsWith("/password"));
    }

    /**
     * O pedido de relatório entra aqui: pode chamar a IA paga e ocupa a fila de montagem que é de todos
     * (achado M-1 da revisão do relatório assíncrono). Consultar e baixar relatório seguem no balde geral.
     */
    private boolean isAiPath(String path) {
        return path != null && (path.contains("/v1/agent") || path.contains("/v1/ai")
                || path.contains("/v1/reports/generate"));
    }

    /** Só o envio (POST /reports/{id}/email); a prévia e o destinatário (GET) seguem no balde geral. */
    private boolean isReportEmailSend(String path, String method) {
        return "POST".equalsIgnoreCase(method) && path != null && path.matches(".*/v1/reports/[^/]+/email/?");
    }

    private Bucket createNewBucket(int limit) {
        return Bucket.builder()
                .addLimit(l -> l.capacity(limit).refillGreedy(limit, Duration.ofMinutes(1)))
                .build();
    }
}
