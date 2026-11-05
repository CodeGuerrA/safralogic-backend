package com.safralogic.backend.shared.upload;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.web.embedded.EmbeddedWebServerFactoryCustomizerAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.MultipartAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.shared.exception.handler.AdvancedGlobalExceptionHandler;

/**
 * Limite de upload no Tomcat de verdade, com os valores do application.properties de produção
 * (o de teste o esconde no classpath). O MockMvc não tem conexão: não enxerga o caso que quebrava,
 * o Tomcat fechando o socket no meio do envio, quando o cliente perdia o 413 e via "connection reset".
 * A sonda escreve o corpo inteiro antes de ler a resposta, como o Dio do app.
 */
@SpringBootTest(classes = UploadLimitOverRealTomcatTest.UploadLimitApp.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "file:src/main/resources/application.properties")
class UploadLimitOverRealTomcatTest {

    private static final int MB = 1024 * 1024;

    @LocalServerPort
    private int port;

    @Test
    void uploadFarAboveTheRequestLimit_answers413_inPortuguese_withoutCuttingTheConnection() throws Exception {
        String response = sendMultipart(30 * MB);

        assertThat(response).startsWith("HTTP/1.1 413");
        assertThat(response).contains("Arquivo grande demais");
    }

    @Test
    void uploadAboveTheFileLimit_belowTheRequestLimit_answers413() throws Exception {
        String response = sendMultipart(20 * MB + MB / 2);

        assertThat(response).startsWith("HTTP/1.1 413");
        assertThat(response).contains("Arquivo grande demais");
    }

    @Test
    void uploadAboveTheBusinessCeiling_belowTheServletLimit_reachesTheController() throws Exception {
        String response = sendMultipart(19 * MB);

        assertThat(response).startsWith("HTTP/1.1 200");
        assertThat(response).contains(String.valueOf(19 * MB));
    }

    @Test
    void multipartWithWrongPartName_answers400_inPortuguese() throws Exception {
        String response = sendMultipart("foto", 1024);

        assertThat(response).startsWith("HTTP/1.1 400");
        assertThat(response).contains("Parte do envio ausente");
    }

    private String sendMultipart(int fileBytes) throws IOException {
        return sendMultipart("file", fileBytes);
    }

    /** Um IOException na escrita é a falha que este teste existe para pegar: não é tratado aqui. */
    private String sendMultipart(String partName, int fileBytes) throws IOException {
        String boundary = "----limite";
        byte[] partHead = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + partName + "\"; filename=\"a.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] partTail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        long contentLength = partHead.length + (long) fileBytes + partTail.length;
        String requestHead = "POST /probe HTTP/1.1\r\nHost: localhost\r\nContent-Type: multipart/form-data; boundary="
                + boundary + "\r\nContent-Length: " + contentLength + "\r\nConnection: close\r\n\r\n";

        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - teste fala só com o Tomcat embutido em localhost, sem dado sensível
        try (Socket socket = new Socket("localhost", port)) {
            OutputStream out = socket.getOutputStream();
            out.write(requestHead.getBytes(StandardCharsets.UTF_8));
            out.write(partHead);
            byte[] chunk = new byte[64 * 1024];
            for (int left = fileBytes; left > 0; left -= chunk.length) {
                out.write(chunk, 0, Math.min(left, chunk.length));
            }
            out.write(partTail);
            out.flush();
            return readAll(socket.getInputStream());
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream response = new ByteArrayOutputStream();
        in.transferTo(response);
        return response.toString(StandardCharsets.UTF_8);
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ ServletWebServerFactoryAutoConfiguration.class,
            EmbeddedWebServerFactoryCustomizerAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
            WebMvcAutoConfiguration.class, MultipartAutoConfiguration.class, JacksonAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class, MessageSourceAutoConfiguration.class })
    @ComponentScan(basePackageClasses = AdvancedGlobalExceptionHandler.class)
    @Import(ProbeController.class)
    static class UploadLimitApp {
    }

    @RestController
    static class ProbeController {

        @PostMapping("/probe")
        long receive(@RequestParam("file") MultipartFile file) {
            return file.getSize();
        }
    }
}
