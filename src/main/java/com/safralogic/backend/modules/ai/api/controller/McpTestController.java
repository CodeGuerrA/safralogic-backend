package com.safralogic.backend.modules.ai.api.controller;

import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.ai.infrastructure.adapter.mcp.McpToolProvider;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/mcp-test")
@RequiredArgsConstructor
public class McpTestController {

    private final McpToolProvider mcpToolProvider;

    @GetMapping("/list")
    public Mono<String> listTools() {
        return mcpToolProvider.listTools();
    }

    @PostMapping("/call")
    public Mono<String> callTool(@RequestParam String name, @RequestBody String argsJson) {
        return mcpToolProvider.callTool(name, argsJson);
    }

    @PostMapping("/reconnect")
    public String reconnect() {
        mcpToolProvider.reconnect();
        return "Manual reconnection triggered.";
    }
}
