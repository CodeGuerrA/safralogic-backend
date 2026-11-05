package com.safralogic.backend.shared.sync;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/**
 * If-Match opcional nos PUT e PATCH. O adapter de escrita chama {@link #verify} DENTRO da própria
 * transação, depois de travar a linha (SELECT ... FOR UPDATE): o segundo de dois PUT simultâneos
 * espera o primeiro confirmar, relê a versão nova e recebe 412. Sem o cabeçalho, ou fora de
 * PUT/PATCH (criação, evento, rotina interna), não faz nada: o web segue igual.
 */
@Component
public class IfMatchPrecondition {

    /** Confere a linha recém-travada; sem linha (id inexistente), a gravação segue e falha como antes. */
    public void verify(Optional<? extends ChangeTracked> locked) {
        locked.ifPresent(current -> verify(current.getCreatedAt(), current.getUpdatedAt()));
    }

    public void verify(LocalDateTime createdAt, LocalDateTime updatedAt) {
        String ifMatch = currentIfMatch();
        if (ifMatch == null) {
            return;
        }
        String current = ETags.of(createdAt, updatedAt).orElse(null);
        if (!ETags.matches(ifMatch, current)) {
            throw new PreconditionFailedException("If-Match não confere com a versão atual: " + current);
        }
    }

    private String currentIfMatch() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) {
            return null;
        }
        HttpServletRequest request = servlet.getRequest();
        String method = request.getMethod();
        if (!"PUT".equalsIgnoreCase(method) && !"PATCH".equalsIgnoreCase(method)) {
            return null;
        }
        String header = request.getHeader("If-Match");
        return header == null || header.isBlank() ? null : header;
    }
}
