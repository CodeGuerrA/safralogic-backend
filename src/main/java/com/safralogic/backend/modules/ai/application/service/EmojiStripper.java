package com.safralogic.backend.modules.ai.application.service;

import java.util.regex.Pattern;

/**
 * Tira os emojis do texto que o assistente manda à tela. Os prompts não têm mais emoji, mas o modelo escreve os seus
 * (lupa no título, documento ao lado da bula), e emoji no lugar de ícone é proibido no produto. A regra no prompt
 * depende do modelo obedecer; aqui vale sempre, para todos os especialistas.
 */
final class EmojiStripper {

    /**
     * Um emoji inteiro: o pictograma (Extended_Pictographic, do JDK 21), os modificadores de tom de pele, o seletor de
     * variação (FE0F), o ZWJ que cola as sequências e o keycap (20E3). Ficam de fora ©, ® e ™, que são pictogramas
     * para o Unicode mas sinais de texto. Não usa \p{IsEmoji}, que também pega dígitos, # e *. Leva junto um espaço
     * logo depois, para "📄 Bula" virar "Bula".
     */
    private static final Pattern EMOJI = Pattern.compile(
            "(?:[\\p{IsExtended_Pictographic}&&[^\\u00A9\\u00AE\\u2122]]|\\p{IsEmoji_Modifier}|[\\uFE0F\\u200D\\u20E3])+ ?");

    private EmojiStripper() {
    }

    static String strip(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return EMOJI.matcher(text).replaceAll("");
    }
}
