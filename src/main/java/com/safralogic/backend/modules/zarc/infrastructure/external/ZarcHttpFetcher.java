package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Flow;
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
 * - falha não deixa arquivo parcial no disco;
 * - teto de bytes: o catálogo (que vem inteiro para a memória) e o arquivo da safra (disco) são cortados ao passar do
 *   limite, com erro claro e sem arquivo parcial.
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
    private final long catalogMaxBytes;
    private final long downloadMaxBytes;

    ZarcHttpFetcher(HttpClient client, ZarcUrlPolicy policy, Duration headerTimeout, Duration totalTimeout,
            long catalogMaxBytes, long downloadMaxBytes) {
        this.client = client;
        this.policy = policy;
        this.headerTimeout = headerTimeout;
        this.totalTimeout = totalTimeout;
        this.catalogMaxBytes = catalogMaxBytes;
        this.downloadMaxBytes = downloadMaxBytes;
    }

    String getString(URI uri) {
        long deadline = System.nanoTime() + totalTimeout.toNanos();
        URI current = uri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            HttpResponse<String> response = await(client.sendAsync(request(current),
                    limited(HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), catalogMaxBytes)), deadline);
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
                        limited(HttpResponse.BodyHandlers.ofFile(file, StandardOpenOption.CREATE,
                                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING), downloadMaxBytes)),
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

    private static <T> HttpResponse.BodyHandler<T> limited(HttpResponse.BodyHandler<T> delegate, long maxBytes) {
        return info -> new LimitedSubscriber<>(delegate.apply(info), maxBytes);
    }

    /**
     * Repassa o corpo ao destino contando os bytes; ao passar do teto cancela a leitura e falha o destino (o arquivo
     * parcial é apagado por quem chamou). O servidor pode mentir no Content-Length, por isso a contagem é do que chega.
     */
    private static final class LimitedSubscriber<T> implements HttpResponse.BodySubscriber<T> {

        private final HttpResponse.BodySubscriber<T> delegate;
        private final long maxBytes;
        private Flow.Subscription subscription;
        private long received;
        private boolean exceeded;

        LimitedSubscriber(HttpResponse.BodySubscriber<T> delegate, long maxBytes) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
        }

        @Override
        public java.util.concurrent.CompletionStage<T> getBody() {
            return delegate.getBody();
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            delegate.onSubscribe(subscription);
        }

        @Override
        public void onNext(List<ByteBuffer> item) {
            if (exceeded) {
                return;
            }
            for (ByteBuffer buffer : item) {
                received += buffer.remaining();
            }
            if (received > maxBytes) {
                exceeded = true;
                subscription.cancel();
                delegate.onError(new IllegalStateException(
                        "A fonte do ZARC passou do limite de " + maxBytes + " bytes; a carga foi abortada"));
                return;
            }
            delegate.onNext(item);
        }

        @Override
        public void onError(Throwable throwable) {
            if (!exceeded) {
                delegate.onError(throwable);
            }
        }

        @Override
        public void onComplete() {
            if (!exceeded) {
                delegate.onComplete();
            }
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
