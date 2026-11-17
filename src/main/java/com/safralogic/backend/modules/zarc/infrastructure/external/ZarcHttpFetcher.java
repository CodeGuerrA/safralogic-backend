package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * As duas buscas de rede do ZARC (catálogo em texto e arquivo da safra em disco), com três garantias:
 *
 * - prazo TOTAL: o timeout do HttpRequest só cobre a chegada do cabeçalho; no Java 21 uma conexão que para no meio do
 *   corpo ficaria presa para sempre (JDK-8208693, JDK-8370631). Aqui o futuro tem prazo e é cancelado ao estourar;
 * - redirecionamento seguido à mão, cada salto conferido na {@link ZarcUrlPolicy}, no máximo {@value #MAX_REDIRECTS};
 * - falha não deixa arquivo parcial no disco.
 *
 * User-Agent: NÃO se define um. Medido em 17/11/2026, o servidor do MAPA derruba a conexão (curl, saída 56) com
 * "curl/8.7.1" e sem User-Agent, e responde 200 com o padrão do HttpClient do Java ("Java-http-client/21.0.5").
 * Trocar o padrão é arriscar a conexão: quem mexer aqui precisa provar contra o MAPA de verdade (teste "external").
 *
 * O cliente recebido tem de ter {@code followRedirects(NEVER)} (o padrão do JDK).
 */
final class ZarcHttpFetcher {

    private static final int MAX_REDIRECTS = 5;

    private final HttpClient client;
    private final ZarcUrlPolicy policy;
    private final Duration headerTimeout;
    private final Duration totalTimeout;

    ZarcHttpFetcher(HttpClient client, ZarcUrlPolicy policy, Duration headerTimeout, Duration totalTimeout) {
        this.client = client;
        this.policy = policy;
        this.headerTimeout = headerTimeout;
        this.totalTimeout = totalTimeout;
    }

    String getString(URI uri) {
        long deadline = System.nanoTime() + totalTimeout.toNanos();
        URI current = uri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            HttpResponse<String> response = await(client.sendAsync(request(current),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)), deadline);
            if (isRedirect(response.statusCode())) {
                current = nextHop(current, response);
                continue;
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException("A fonte do ZARC respondeu HTTP " + response.statusCode());
            }
            return response.body();
        }
        throw new IllegalStateException("Redirecionamentos demais na fonte do ZARC");
    }

    /** Baixa o corpo para {@code file}; se falhar por qualquer motivo, o arquivo não fica. */
    void downloadTo(URI uri, Path file) {
        long deadline = System.nanoTime() + totalTimeout.toNanos();
        try {
            URI current = uri;
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                HttpResponse<Path> response = await(client.sendAsync(request(current),
                        HttpResponse.BodyHandlers.ofFile(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                                StandardOpenOption.TRUNCATE_EXISTING)),
                        deadline);
                if (isRedirect(response.statusCode())) {
                    current = nextHop(current, response);
                    continue;
                }
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("A fonte do ZARC respondeu HTTP " + response.statusCode());
                }
                return;
            }
            throw new IllegalStateException("Redirecionamentos demais na fonte do ZARC");
        } catch (RuntimeException e) {
            deleteQuietly(file);
            throw e;
        }
    }

    private HttpRequest request(URI uri) {
        return HttpRequest.newBuilder(uri)
                .timeout(headerTimeout)
                .GET()
                .build();
    }

    private URI nextHop(URI current, HttpResponse<?> response) {
        String location = response.headers().firstValue("Location")
                .orElseThrow(() -> new IllegalStateException("Redirecionamento sem destino na fonte do ZARC"));
        return policy.require(current.resolve(location).toString());
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private <T> T await(CompletableFuture<T> future, long deadlineNanos) {
        long remaining = deadlineNanos - System.nanoTime();
        try {
            if (remaining <= 0) {
                throw new TimeoutException();
            }
            return future.get(remaining, TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new IllegalStateException("Estourou o prazo total de " + totalTimeout.toSeconds()
                    + " s para baixar da fonte do ZARC");
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Importação do ZARC interrompida", e);
        } catch (ExecutionException e) {
            throw unwrap(e.getCause() == null ? e : e.getCause());
        }
    }

    /** A causa de uma falha do futuro como exceção sem checagem: E/S vira {@link UncheckedIOException}; o resto sobe como veio. */
    static RuntimeException unwrap(Throwable cause) {
        try {
            throw cause;
        } catch (IOException e) {
            return new UncheckedIOException(e);
        } catch (RuntimeException e) {
            return e;
        } catch (Throwable other) {
            return new IllegalStateException("Falha ao baixar da fonte do ZARC", other);
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // o chamador apaga o diretório temporário; aqui só se tenta não deixar sobra
        }
    }
}
