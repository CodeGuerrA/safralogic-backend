package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpServer;

/** O download contra um servidor local de verdade: prazo total, redirecionamento conferido e arquivo limpo na falha. */
class ZarcHttpFetcherTest {

    @TempDir
    Path tempDir;

    private HttpServer server;
    private String base;
    private final AtomicInteger secretHits = new AtomicInteger();
    private final CountDownLatch releaseStalled = new CountDownLatch(1);

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok.csv", exchange -> {
            byte[] body = "a;b\n1;2\n".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.createContext("/stalled.csv", exchange -> {
            exchange.sendResponseHeaders(200, 1_000_000);
            OutputStream out = exchange.getResponseBody();
            out.write(new byte[1000]);
            out.flush();
            try {
                releaseStalled.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.createContext("/big", exchange -> {
            // Content-Length mentindo (corpo maior que o anunciado não é possível), então anuncia o real: 5000 bytes
            byte[] body = new byte[5000];
            java.util.Arrays.fill(body, (byte) 'x');
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.createContext("/to-ok", exchange -> {
            exchange.getResponseHeaders().add("Location", "/ok.csv");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/to-other-host", exchange -> {
            exchange.getResponseHeaders().add("Location", "http://localhost:" + server.getAddress().getPort() + "/secret");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/secret", exchange -> {
            secretHits.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.createContext("/loop", exchange -> {
            exchange.getResponseHeaders().add("Location", "/loop");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/missing", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        releaseStalled.countDown();
        server.stop(0);
    }

    private ZarcHttpFetcher fetcher(Duration total) {
        return fetcher(total, 1 << 20, 1 << 20);
    }

    private ZarcHttpFetcher fetcher(Duration total, long catalogMaxBytes, long downloadMaxBytes) {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        return new ZarcHttpFetcher(client, new ZarcUrlPolicy(Set.of("127.0.0.1"), false), Duration.ofSeconds(5), total,
                catalogMaxBytes, downloadMaxBytes);
    }

    @Test
    @DisplayName("Baixa o corpo inteiro para o arquivo")
    void downloadTo_validBody_gravaOBodyNoFile() throws IOException {
        Path file = tempDir.resolve("a.csv");

        fetcher(Duration.ofSeconds(10)).downloadTo(URI.create(base + "/ok.csv"), file);

        assertEquals("a;b\n1;2\n", Files.readString(file));
    }

    @Test
    @DisplayName("Conexão parada no meio do corpo estoura no prazo total e não deixa arquivo")
    void downloadTo_stalledBody_estouraOTimeoutESemDeixarFile() {
        Path file = tempDir.resolve("stalled.csv");
        long started = System.nanoTime();

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> fetcher(Duration.ofSeconds(1)).downloadTo(URI.create(base + "/stalled.csv"), file));

        assertTrue(Duration.ofNanos(System.nanoTime() - started).toSeconds() < 5, "o prazo total tem de valer");
        assertTrue(error.getMessage().contains("prazo"), error.getMessage());
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("Redirecionamento para o mesmo host é seguido")
    void downloadTo_redirectDentroDaAllowlist_segue() throws IOException {
        Path file = tempDir.resolve("a.csv");

        fetcher(Duration.ofSeconds(10)).downloadTo(URI.create(base + "/to-ok"), file);

        assertEquals("a;b\n1;2\n", Files.readString(file));
    }

    @Test
    @DisplayName("Redirecionamento para host fora da lista é recusado antes de qualquer requisição a ele")
    void downloadTo_redirectForaDaAllowlist_recusa() {
        Path file = tempDir.resolve("a.csv");

        assertThrows(IllegalStateException.class,
                () -> fetcher(Duration.ofSeconds(10)).downloadTo(URI.create(base + "/to-other-host"), file));

        assertEquals(0, secretHits.get());
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("Laço de redirecionamento é cortado")
    void downloadTo_redirectLoop_corta() {
        assertThrows(IllegalStateException.class, () -> fetcher(Duration.ofSeconds(10))
                .downloadTo(URI.create(base + "/loop"), tempDir.resolve("a.csv")));
    }

    @Test
    @DisplayName("Resposta que não é 200 falha e não deixa arquivo")
    void downloadTo_statusNon200_lancaExceptionSemDeixarFile() {
        Path file = tempDir.resolve("a.csv");

        assertThrows(IllegalStateException.class,
                () -> fetcher(Duration.ofSeconds(10)).downloadTo(URI.create(base + "/missing"), file));
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("O catálogo (texto) segue as mesmas regras de redirecionamento")
    void getString_redirect_segueAsMesmasRules() {
        assertEquals("a;b\n1;2\n", fetcher(Duration.ofSeconds(10)).getString(URI.create(base + "/to-ok")));
    }

    @Test
    void unwrap_ioException_viraUncheckedIo() {
        var cause = new IOException("falhou");

        var result = ZarcHttpFetcher.unwrap(cause);

        assertTrue(result instanceof java.io.UncheckedIOException);
        assertEquals(cause, result.getCause());
    }

    @Test
    void unwrap_runtimeException_devolveIgual() {
        var cause = new IllegalArgumentException("x");

        assertEquals(cause, ZarcHttpFetcher.unwrap(cause));
    }

    @Test
    void unwrap_error_viraIllegalState() {
        var cause = new AssertionError("y");

        var result = ZarcHttpFetcher.unwrap(cause);

        assertTrue(result instanceof IllegalStateException);
        assertEquals(cause, result.getCause());
    }

    @Test
    @DisplayName("Arquivo acima do teto: falha com erro claro e apaga o arquivo parcial")
    void downloadTo_acimaDoTeto_falhaEApagaOFile() {
        Path file = tempDir.resolve("big.csv");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> fetcher(Duration.ofSeconds(10), 1 << 20, 1000).downloadTo(URI.create(base + "/big"), file));

        assertTrue(error.getMessage().contains("limite de 1000 bytes"), error.getMessage());
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("Arquivo no teto exato passa")
    void downloadTo_noTeto_baixa() throws IOException {
        Path file = tempDir.resolve("big.csv");

        fetcher(Duration.ofSeconds(10), 1 << 20, 5000).downloadTo(URI.create(base + "/big"), file);

        assertEquals(5000, Files.size(file));
    }

    @Test
    @DisplayName("Catálogo acima do teto: falha com erro claro em vez de encher a memória")
    void getString_acimaDoTeto_falha() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> fetcher(Duration.ofSeconds(10), 1000, 1 << 20).getString(URI.create(base + "/big")));

        assertTrue(error.getMessage().contains("limite de 1000 bytes"), error.getMessage());
    }

    @Test
    @DisplayName("Catálogo dentro do teto é lido inteiro")
    void getString_dentroDoTeto_devolveOCorpo() {
        assertEquals(5000, fetcher(Duration.ofSeconds(10), 5000, 1 << 20).getString(URI.create(base + "/big")).length());
    }
}
