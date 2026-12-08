package com.safralogic.backend.modules.ai.infrastructure.agent.privacy;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.advisor.SessionTurnAdvisor;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;

import lombok.RequiredArgsConstructor;

/**
 * Defesa em profundidade da LGPD: o CPF/CNPJ se digita no cartão, mas se a pessoa escrever o número no chat, ele
 * sai da mensagem antes de chegar ao modelo (Anthropic, fora do Brasil) e antes de entrar na memória da conversa.
 * Só troca o que passa no dígito verificador ({@link DocumentNumberCheck}, a regra do cadastro de produtor): outros
 * números (área, quantidade, data) ficam como estão.
 *
 * <p>
 * Padrão da documentação do Spring AI para advisor próprio ({@code BaseAdvisor.before} com
 * {@code augmentUserMessage}): troca só o texto da mensagem da pessoa; a mídia anexada continua no lugar.
 */
@Component
@RequiredArgsConstructor
public class DocumentMaskingAdvisor implements BaseAdvisor {

    /** O que fica no lugar do número, no prompt e na memória. */
    public static final String PLACEHOLDER = "[documento omitido]";

    /**
     * Antes do {@link SessionTurnAdvisor} (que grava a pergunta na memória) e do laço de ferramentas: o modelo e a
     * memória só veem o texto já mascarado, e o advisor roda uma vez por pergunta.
     */
    public static final int ORDER = SessionTurnAdvisor.DEFAULT_ORDER - 100;

    /**
     * Candidato: de 11 a 14 dígitos seguidos, com ponto, hífen ou barra entre eles (529.982.247-25,
     * 11.222.333/0001-81 ou só os dígitos), sem dígito colado antes nem depois. Quem decide é o dígito verificador.
     */
    private static final Pattern CANDIDATE = Pattern.compile("(?<!\\d)\\d(?:[./-]?\\d){10,13}(?!\\d)");

    /**
     * Palavra de telefone no trecho sem dígitos logo antes do número: o contexto que o Presidio usa para pesar um
     * reconhecedor, aqui no sentido contrário.
     */
    private static final Pattern PHONE_WORD = Pattern.compile("(?iu)(?:whats\\s?app|zap|celular|telefone|fone)");

    /** Tudo até o último dígito: o que sobra é o trecho sem número colado antes do candidato. */
    private static final Pattern UP_TO_LAST_DIGIT = Pattern.compile("(?s)^.*\\d");

    /** Palavra de documento no mesmo trecho: com ela, o número é tratado como documento. */
    private static final Pattern DOCUMENT_WORD = Pattern.compile("(?iu)\\b(?:cpf|cnpj|documento)\\b");

    /** Quanto do texto antes do número se olha para achar a palavra de telefone. */
    private static final int CONTEXT_WINDOW = 40;

    /** DDDs em uso no Brasil (Anatel): fora deles, 11 dígitos não são celular. */
    private static final Set<String> AREA_CODES = Set.of("11", "12", "13", "14", "15", "16", "17", "18", "19", "21",
            "22", "24", "27", "28", "31", "32", "33", "34", "35", "37", "38", "41", "42", "43", "44", "45", "46", "47",
            "48", "49", "51", "53", "54", "55", "61", "62", "63", "64", "65", "66", "67", "68", "69", "71", "73", "74",
            "75", "77", "79", "81", "82", "83", "84", "85", "86", "87", "88", "89", "91", "92", "93", "94", "95", "96",
            "97", "98", "99");

    private final DocumentNumberCheck documentCheck;

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        UserMessage user = request.prompt().getUserMessage();
        String text = user == null ? null : user.getText();
        if (text == null || text.isEmpty()) {
            return request;
        }
        String masked = mask(text);
        if (masked.equals(text)) {
            return request;
        }
        return request.mutate().prompt(request.prompt().augmentUserMessage(masked)).build();
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        return response;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    /**
     * O texto com cada CPF/CNPJ válido trocado por {@link #PLACEHOLDER}. Um celular passa no dígito verificador do CPF
     * em cerca de 1% dos casos; esse só fica quando o contexto não deixa dúvida (ver {@link #isClearlyMobile}). Na
     * dúvida, cobre: perder um WhatsApp custa uma pergunta, vazar um CPF ao modelo não tem volta.
     */
    public String mask(String text) {
        return CANDIDATE.matcher(text).replaceAll(match -> {
            String number = match.group();
            boolean document = documentCheck.parse(number).isPresent()
                    && !isClearlyMobile(number, text.substring(Math.max(0, match.start() - CONTEXT_WINDOW),
                            match.start()));
            return document ? PLACEHOLDER : Matcher.quoteReplacement(number);
        });
    }

    /**
     * Só dígitos com cara de celular (DDD em uso + 9 + 8 dígitos), com "WhatsApp", "celular", "telefone", "zap" ou
     * "fone" no trecho sem dígitos logo antes, e sem "CPF", "CNPJ" ou "documento" nesse mesmo trecho.
     */
    private static boolean isClearlyMobile(String number, String before) {
        boolean mobileShape = number.length() == 11 && number.chars().allMatch(Character::isDigit)
                && AREA_CODES.contains(number.substring(0, 2)) && number.charAt(2) == '9';
        if (!mobileShape) {
            return false;
        }
        String context = UP_TO_LAST_DIGIT.matcher(before).replaceFirst("");
        return PHONE_WORD.matcher(context).find() && !DOCUMENT_WORD.matcher(context).find();
    }
}
