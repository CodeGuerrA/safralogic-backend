package com.safralogic.backend.shared.config.security.filter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Requisição HTTP crua contra o Tomcat embutido. Socket direto, e não um cliente HTTP, para o teste
 * escrever o X-Forwarded-For que quiser, como um cliente mal-intencionado escreveria.
 */
final class RealTomcatHttp {

    private RealTomcatHttp() {
    }

    static String send(int port, String method, String path, String forwardedFor) throws IOException {
        StringBuilder request = new StringBuilder()
                .append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
                .append("Host: localhost\r\nContent-Length: 0\r\nConnection: close\r\n");
        if (forwardedFor != null) {
            request.append("X-Forwarded-For: ").append(forwardedFor).append("\r\n");
        }
        request.append("\r\n");
        // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket - teste fala só com o Tomcat embutido em localhost, sem dado sensível
        try (Socket socket = new Socket("localhost", port)) {
            OutputStream out = socket.getOutputStream();
            out.write(request.toString().getBytes(StandardCharsets.UTF_8));
            out.flush();
            InputStream in = socket.getInputStream();
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            in.transferTo(response);
            return response.toString(StandardCharsets.UTF_8);
        }
    }
}
