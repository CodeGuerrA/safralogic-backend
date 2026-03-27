package com.safralogic.backend.modules.ai.infrastructure.external.embrapa;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClient;

import com.safralogic.backend.modules.ai.infrastructure.config.AgroApiProperties;

@ExtendWith(MockitoExtension.class)
class AgroApiClientTest {

    @Mock
    private RestClient restClient;
    @Mock
    private RestClient.RequestBodyUriSpec uriSpec;
    @Mock
    private RestClient.RequestBodySpec bodySpec;
    @Mock
    private RestClient.ResponseSpec responseSpec;

    private AgroApiClient client;

    @BeforeEach
    void setUp() {
        AgroApiProperties props = new AgroApiProperties(
                "https://api.cnptia.embrapa.br/token",
                "https://api.cnptia.embrapa.br/respondeagro/v1",
                "client-id",
                "client-secret");
        client = new AgroApiClient(props, restClient);
        client.injectTokenForTest("test-token", java.time.Instant.now().getEpochSecond() + 3600);
    }

}
