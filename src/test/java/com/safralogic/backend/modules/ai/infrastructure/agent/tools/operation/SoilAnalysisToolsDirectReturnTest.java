package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.execution.ToolCallResultConverter;

/**
 * O texto do laudo (de terceiro, o laboratório) não volta para um agente que tem ferramentas de
 * escrita: a ferramenta devolve direto ao usuário, e o texto deve chegar como está, sem a
 * codificação JSON que o conversor padrão do Spring AI aplica a String.
 */
class SoilAnalysisToolsDirectReturnTest {

    private static Tool toolOf(String methodName) throws Exception {
        Method method = SoilAnalysisTools.class.getMethod(methodName, Long.class, ToolContext.class);
        return method.getAnnotation(Tool.class);
    }

    @Test
    void extractSoilAnalysisData_returnsDirectlyToTheUser_withTheTextAsIs() throws Exception {
        Tool tool = toolOf("extractSoilAnalysisData");

        assertThat(tool.returnDirect()).isTrue();
        ToolCallResultConverter converter = tool.resultConverter().getDeclaredConstructor().newInstance();
        String markdown = "## Lab | 2026-08-01 | 1 amostras\n> **Leitura para consulta:** aviso";
        assertThat(converter.convert(markdown, String.class)).isEqualTo(markdown);
    }

    @Test
    void listSoilAnalysesByField_stillGoesBackToTheAgent() throws Exception {
        Method method = SoilAnalysisTools.class.getMethod("listSoilAnalysesByField", String.class, ToolContext.class);

        assertThat(method.getAnnotation(Tool.class).returnDirect()).isFalse();
    }
}
