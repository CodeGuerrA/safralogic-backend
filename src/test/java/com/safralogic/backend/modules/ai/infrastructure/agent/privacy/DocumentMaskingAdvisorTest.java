package com.safralogic.backend.modules.ai.infrastructure.agent.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.MemoryAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeTypeUtils;

import com.safralogic.backend.modules.ai.infrastructure.agent.memory.ConversationMemoryAdvisors;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.operation.CapturingChatModel;

/**
 * Defesa em profundidade da LGPD: o CPF/CNPJ que a pessoa escrever no chat não chega ao modelo nem à memória da
 * conversa. Só o que passa no dígito verificador é trocado; os outros números ficam. Modelo falso, nenhuma chamada paga.
 */
class DocumentMaskingAdvisorTest {

    private static final String MASK = DocumentMaskingAdvisor.PLACEHOLDER;

    private final DocumentMaskingAdvisor advisor = DocumentMaskingFixtures.advisor();
    private final SessionService sessions = DefaultSessionService.builder()
            .sessionRepository(InMemorySessionRepository.builder().build())
            .build();

    @Test
    void mask_validCpfWithPunctuation_andOnlyDigits_bothBecomeThePlaceholder() {
        assertThat(advisor.mask("CPF 529.982.247-25, ou 52998224725.")).isEqualTo("CPF " + MASK + ", ou " + MASK + ".");
    }

    @Test
    void mask_validCnpjWithPunctuation_andOnlyDigits_bothBecomeThePlaceholder() {
        assertThat(advisor.mask("CNPJ 11.222.333/0001-81 e 11222333000181"))
                .isEqualTo("CNPJ " + MASK + " e " + MASK);
    }

    @Test
    void mask_elevenDigitsThatFailTheCheckDigit_andOtherNumbers_areKept() {
        String text = "Número 52998224726, área de 120,5 ha, 3500 kg em 12/05/2026, telefone (65) 99999-8888.";

        assertThat(advisor.mask(text)).isEqualTo(text);
    }

    /** 65999998832 e 65981234539 passam no dígito verificador do CPF, mas são celular (DDD + 9) logo após a palavra. */
    @Test
    void mask_mobileThatPassesTheCpfCheck_rightAfterAPhoneWord_isKept() {
        String text = "Meu WhatsApp é 65999998832 e o celular 65981234539. Telefone: 65999998832";

        assertThat(advisor.mask(text)).isEqualTo(text);
    }

    /** Na dúvida, cobre: palavra de documento junto, número sem cara de celular ou sem palavra de telefone antes. */
    @Test
    void mask_cpfShapedNumber_withoutAClearPhoneContext_isStillMasked() {
        assertThat(advisor.mask("CPF/WhatsApp: 65999998832")).isEqualTo("CPF/WhatsApp: " + MASK);
        assertThat(advisor.mask("whatsapp e documento 65999998832")).isEqualTo("whatsapp e documento " + MASK);
        assertThat(advisor.mask("o número 65999998832")).isEqualTo("o número " + MASK);
        assertThat(advisor.mask("WhatsApp 52998224725")).isEqualTo("WhatsApp " + MASK);
        assertThat(advisor.mask("celular 659.999.988-32")).isEqualTo("celular " + MASK);
        assertThat(advisor.mask("telefone 1 2 3 x 65999998832")).isEqualTo("telefone 1 2 3 x " + MASK);
    }

    @Test
    void mask_aValidCpfInsideALongerRunOfDigits_isKept() {
        String text = "protocolo 9952998224725";

        assertThat(advisor.mask(text)).isEqualTo(text);
    }

    @Test
    void chatClient_theModelAndTheConversationMemory_onlySeeTheMaskedText() {
        CapturingChatModel model = new CapturingChatModel("Ok.");
        ChatClient agent = ChatClient.builder(model)
                .defaultAdvisors(ConversationMemoryAdvisors.create(sessions, advisor))
                .build();

        agent.prompt()
                .user("Cadastre a Ana Lima, CPF 529.982.247-25")
                .advisors(a -> a.param(MemoryAdvisor.CONVERSATION_ID, "u1"))
                .stream()
                .content()
                .collectList()
                .block();

        String sentToTheModel = model.prompts().get(0).getUserMessage().getText();
        assertThat(sentToTheModel).isEqualTo("Cadastre a Ana Lima, CPF " + MASK).doesNotContain("529");
        assertThat(sessions.getMessages("u1")).extracting(Message::getText)
                .contains("Cadastre a Ana Lima, CPF " + MASK)
                .noneMatch(text -> text != null && text.contains("529.982.247-25"));
    }

    @Test
    void chatClient_theAttachedMedia_staysWithTheMaskedMessage() {
        CapturingChatModel model = new CapturingChatModel("Ok.");
        ChatClient agent = ChatClient.builder(model).defaultAdvisors(advisor).build();
        byte[] png = { (byte) 0x89, 'P', 'N', 'G' };

        agent.prompt()
                .user(u -> u.text("Laudo do produtor 52998224725").media(MimeTypeUtils.IMAGE_PNG, new ByteArrayResource(png)))
                .call()
                .content();

        UserMessage sent = model.prompts().get(0).getUserMessage();
        assertThat(sent.getText()).isEqualTo("Laudo do produtor " + MASK);
        List<Media> media = sent.getMedia();
        assertThat(media).hasSize(1);
        assertThat(media.get(0).getMimeType()).isEqualTo(MimeTypeUtils.IMAGE_PNG);
        assertThat(media.get(0).getDataAsByteArray()).isEqualTo(png);
    }

    @Test
    void chatClient_messageWithoutDocument_goesUntouched() {
        CapturingChatModel model = new CapturingChatModel("Ok.");
        ChatClient agent = ChatClient.builder(model).defaultAdvisors(advisor).build();

        agent.prompt().user("Quantos talhões tenho?").call().content();

        assertThat(model.prompts().get(0).getUserMessage().getText()).isEqualTo("Quantos talhões tenho?");
    }
}
