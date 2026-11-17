package com.safralogic.backend.modules.zarc.infrastructure.external;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A URL do CSV vem do JSON do catálogo (dado de fora): só https e o host do MAPA (security-fundamentals, item 8). */
class ZarcUrlPolicyTest {

    private final ZarcUrlPolicy policy = ZarcUrlPolicy.forPortal("https://dados.agricultura.gov.br");

    @Test
    @DisplayName("https no host do MAPA passa, com ou sem a porta 443 e em qualquer caixa")
    void require_officialHost_aceita() {
        URI uri = policy.require("https://dados.agricultura.gov.br/dataset/x/resource/y/download/tabua.csv");
        assertEquals("dados.agricultura.gov.br", uri.getHost());
        assertDoesNotThrow(() -> policy.require("https://DADOS.agricultura.gov.br:443/a.csv"));
    }

    @ParameterizedTest(name = "recusa {0}")
    @ValueSource(strings = {
            "http://dados.agricultura.gov.br/a.csv",
            "https://evil.example.com/a.csv",
            "https://dados.agricultura.gov.br.evil.example.com/a.csv",
            "https://dados.agricultura.gov.br@evil.example.com/a.csv",
            "https://evil.example.com/dados.agricultura.gov.br/a.csv",
            "https://dados.agricultura.gov.br:8443/a.csv",
            "https://169.254.169.254/latest/meta-data/",
            "https://localhost/a.csv",
            "file:///etc/passwd",
            "ftp://dados.agricultura.gov.br/a.csv",
            "gopher://dados.agricultura.gov.br/",
            "",
            "   ",
            "não é url",
            "https:///sem-host"
    })
    @DisplayName("Esquema, host, porta ou usuário fora da lista são recusados")
    void require_invalidUrl_recusa(String url) {
        assertThrows(IllegalStateException.class, () -> policy.require(url));
    }

    @Test
    @DisplayName("URL nula é recusada")
    void require_nullUrl_recusa() {
        assertThrows(IllegalStateException.class, () -> policy.require(null));
    }

    @Test
    @DisplayName("O host do catálogo configurado entra na lista junto com o do MAPA")
    void require_portalHost_aceita() {
        ZarcUrlPolicy custom = ZarcUrlPolicy.forPortal("https://catalogo.exemplo.gov.br");

        assertDoesNotThrow(() -> custom.require("https://catalogo.exemplo.gov.br/a.csv"));
        assertDoesNotThrow(() -> custom.require("https://dados.agricultura.gov.br/a.csv"));
        assertThrows(IllegalStateException.class, () -> custom.require("https://evil.example.com/a.csv"));
    }

    @Test
    @DisplayName("A política de teste (http local) só existe pelo construtor explícito")
    void require_explicitPolicy_aceitaHttp() {
        ZarcUrlPolicy local = new ZarcUrlPolicy(Set.of("127.0.0.1"), false);

        assertDoesNotThrow(() -> local.require("http://127.0.0.1:8080/a.csv"));
        assertThrows(IllegalStateException.class, () -> local.require("http://localhost:8080/a.csv"));
    }
}
