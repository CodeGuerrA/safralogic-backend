package com.safralogic.backend.modules.zarc.infrastructure.external;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lista de destinos permitidos para o que o sistema baixa do MAPA. A URL do CSV vem do JSON do catálogo (dado de
 * fora) e o cliente HTTP seguiria redirecionamentos, então sem esta conferência um catálogo adulterado (ou um
 * redirecionamento) faria o servidor requisitar um endereço interno (SSRF de segunda ordem). Vale para a URL do
 * catálogo e para cada salto de redirecionamento. Regra: security-fundamentals, item 8 (esquema, host e porta contra
 * lista; nunca confiar no destino que veio de fora).
 */
final class ZarcUrlPolicy {

    private static final String OFFICIAL_HOST = "dados.agricultura.gov.br";
    private static final int DEFAULT_HTTPS_PORT = 443;

    private final Set<String> hosts;
    private final boolean httpsOnly;

    /** @param httpsOnly falso só nos testes, que sobem um servidor local sem TLS */
    ZarcUrlPolicy(Set<String> hosts, boolean httpsOnly) {
        this.hosts = hosts.stream().map(host -> host.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        this.httpsOnly = httpsOnly;
    }

    /** Só https, só o host oficial do MAPA e o host do catálogo configurado (que em produção é o mesmo). */
    static ZarcUrlPolicy forPortal(String portalUrl) {
        Set<String> hosts = new HashSet<>(Set.of(OFFICIAL_HOST));
        String portalHost = URI.create(portalUrl).getHost();
        if (portalHost != null) {
            hosts.add(portalHost);
        }
        return new ZarcUrlPolicy(hosts, true);
    }

    /** A URL conferida; {@link IllegalStateException} se o esquema, o host, a porta ou o usuário não são permitidos. */
    URI require(String url) {
        if (url == null || url.isBlank()) {
            throw rejected("vazia");
        }
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            throw rejected("malformada");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean schemeAllowed = httpsOnly ? scheme.equals("https") : scheme.equals("https") || scheme.equals("http");
        if (!schemeAllowed) {
            throw rejected("esquema não permitido");
        }
        if (uri.getUserInfo() != null) {
            throw rejected("com usuário na URL");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!hosts.contains(host)) {
            throw rejected("host fora da lista");
        }
        if (httpsOnly && uri.getPort() != -1 && uri.getPort() != DEFAULT_HTTPS_PORT) {
            throw rejected("porta não permitida");
        }
        return uri;
    }

    private static IllegalStateException rejected(String reason) {
        // a URL não entra na mensagem: vem de fora e pode ser lixo ou ataque
        return new IllegalStateException("URL da fonte do ZARC recusada: " + reason);
    }
}
