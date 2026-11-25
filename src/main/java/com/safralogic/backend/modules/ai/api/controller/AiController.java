package com.safralogic.backend.modules.ai.api.controller;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.ai.api.dto.request.ChatRequest;
import com.safralogic.backend.modules.ai.application.event.ChatEvents;
import com.safralogic.backend.modules.ai.application.facade.AiChatFacade;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiChatFacade aiChatFacade;
    private final ObjectMapper objectMapper;

    @PostMapping(value = "/stream", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@Valid @RequestBody ChatRequest request, @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        return aiChatFacade.sendMessage(request.message(), request.fileBase64(), request.mimeType(), userId)
                .map(this::toJsonEvent);
    }

    /** O botão "Retomar" do cartão da tarefa em espera; a tarefa é a da pessoa do token, nunca a de um id enviado. */
    @PostMapping(value = "/suspended-task/resume", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> resumeSuspendedTask(@AuthenticationPrincipal Jwt jwt) {
        return aiChatFacade.resume(jwt.getSubject()).map(this::toJsonEvent);
    }

    /** O botão "Descartar" do cartão. */
    @DeleteMapping(value = "/suspended-task", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> discardSuspendedTask(@AuthenticationPrincipal Jwt jwt) {
        return aiChatFacade.discard(jwt.getSubject()).map(this::toJsonEvent);
    }

    private String toJsonEvent(String chunk) {
        // Tool events already arrive as serialized JSON — pass through as-is
        if (ChatEvents.isEvent(chunk)) {
            return chunk;
        }
        try {
            return objectMapper.writeValueAsString(new DeltaEvent(chunk));
        } catch (JsonProcessingException e) {
            return "{\"delta\":\"\"}";
        }
    }

    record DeltaEvent(String delta) {
    }

}
