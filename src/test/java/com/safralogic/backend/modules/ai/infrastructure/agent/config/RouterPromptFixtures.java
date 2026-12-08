package com.safralogic.backend.modules.ai.infrastructure.agent.config;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import com.safralogic.backend.modules.ai.application.worker.core.RouteGuide;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;
import com.safralogic.backend.modules.ai.infrastructure.agent.privacy.DocumentMaskingFixtures;

/** O que os testes do roteador compartilham: os guias das {@code @Configuration} reais e o prompt montado com eles. */
public final class RouterPromptFixtures {

    private static final String AI_PACKAGE = "com.safralogic.backend.modules.ai";

    private RouterPromptFixtures() {
    }

    /**
     * Os guias de produção, achados nas {@code @Configuration} reais do módulo (cada método {@code @Bean} que
     * devolve {@link RouteGuide}): um guia esquecido ou fora do scan não aparece aqui, e o prompt falha.
     */
    public static List<RouteGuide> productionGuides() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Configuration.class));
        List<RouteGuide> guides = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(AI_PACKAGE)) {
            Class<?> type = classOf(definition);
            Object config = BeanUtils.instantiateClass(type);
            for (Method method : type.getDeclaredMethods()) {
                if (method.getReturnType() == RouteGuide.class && method.getParameterCount() == 0) {
                    try {
                        guides.add((RouteGuide) method.invoke(config));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }
        return guides;
    }

    /** O texto do sistema que o classificador recebe, tal como o AiConfig o monta; o modelo é falso. */
    public static String routerSystemPrompt(List<RouteGuide> guides) {
        CapturingChatModel model = new CapturingChatModel("SIMPLE_AGRO");
        new AiConfig().routerAgent(ChatClient.builder(model), guides, DocumentMaskingFixtures.advisor()).prompt().user("oi").call().content();
        return model.prompts().get(0).getSystemMessage().getText();
    }

    private static Class<?> classOf(BeanDefinition definition) {
        try {
            return Class.forName(definition.getBeanClassName());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
