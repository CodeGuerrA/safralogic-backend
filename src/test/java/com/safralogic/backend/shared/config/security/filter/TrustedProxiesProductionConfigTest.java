package com.safralogic.backend.shared.config.security.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * Os testes do Spring leem o application.properties de src/test/resources, e os de proxy sobrescrevem a
 * lista; nenhum deles via o valor que vai para produção. Este lê o arquivo de src/main/resources e confere
 * a regex como o RemoteIpValve confere (matcher(ip).matches()).
 */
class TrustedProxiesProductionConfigTest {

    private static final String PRODUCTION_PROPERTIES = "src/main/resources/application.properties";

    private static PropertySourcesPropertyResolver productionResolver(Map<String, Object> environment)
            throws IOException {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new ResourcePropertySource(new FileSystemResource(PRODUCTION_PROPERTIES)));
        sources.addFirst(new MapPropertySource("environment", environment));
        return new PropertySourcesPropertyResolver(sources);
    }

    private static Pattern trustedProxies(Map<String, Object> environment) throws IOException {
        return Pattern.compile(productionResolver(environment).getProperty("server.tomcat.remoteip.internal-proxies"));
    }

    @Test
    void withoutTrustedProxies_onlyTheContainerLoopbackIsTrusted() throws IOException {
        Pattern trusted = trustedProxies(Map.of());

        assertThat(productionResolver(Map.of()).getProperty("server.forward-headers-strategy")).isEqualTo("native");
        assertThat(trusted.matcher("127.0.0.1").matches()).isTrue();
        assertThat(trusted.matcher("0:0:0:0:0:0:0:1").matches()).isTrue();
        assertThat(trusted.matcher("::1").matches()).isTrue();

        // Cliente da LAN chegando direto e gateway da ponte do Docker (userland-proxy): o padrão do Tomcat
        // confiaria nos dois, e eles forjariam o X-Forwarded-For.
        assertThat(trusted.matcher("10.0.0.5").matches()).isFalse();
        assertThat(trusted.matcher("192.168.1.10").matches()).isFalse();
        assertThat(trusted.matcher("172.17.0.1").matches()).isFalse();
        assertThat(trusted.matcher("203.0.113.7").matches()).isFalse();
    }

    @Test
    void withTrustedProxies_onlyTheConfiguredProxyIsTrusted() throws IOException {
        Pattern trusted = trustedProxies(Map.of("TRUSTED_PROXIES", "172\\.18\\.0\\.5"));

        assertThat(trusted.matcher("172.18.0.5").matches()).isTrue();
        assertThat(trusted.matcher("172.18.0.6").matches()).isFalse();
        assertThat(trusted.matcher("127.0.0.1").matches()).isFalse();
    }
}
