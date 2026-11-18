package com.safralogic.backend.modules.ai.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Os emojis que o modelo escreveu nas respostas reais do assistente, e o texto que tem de sobreviver. */
class EmojiStripperTest {

    @Test
    void removesTheEmojiAndTheSpaceAfterIt() {
        assertThat(EmojiStripper.strip("## 🔍 Diagnóstico e Identificação")).isEqualTo("## Diagnóstico e Identificação");
        assertThat(EmojiStripper.strip("💡 **Dica:** peça uma coisa por vez")).isEqualTo("**Dica:** peça uma coisa por vez");
    }

    /** Com seletor de variação (🏷️ = U+1F3F7 U+FE0F), sequência com ZWJ e tom de pele: nada sobra. */
    @Test
    void removesWholeSequences() {
        assertThat(EmojiStripper.strip("📄 Bula, 🏷️ Rótulo")).isEqualTo("Bula, Rótulo");
        assertThat(EmojiStripper.strip("👨‍🌾 Produtor")).isEqualTo("Produtor");
        assertThat(EmojiStripper.strip("👍🏽 Feito")).isEqualTo("Feito");
        assertThat(EmojiStripper.strip("logo acima 👆")).isEqualTo("logo acima ");
    }

    /** Dígitos, acentos, setas de texto, © ® ™ e Markdown não são emoji para o produto. */
    @Test
    void keepsOrdinaryText() {
        String text = "Talhão 01: 120,50 ha, # 3 * 2 → ok © Embrapa® Agrofit™ | [Bula](https://x/b.pdf)";
        assertThat(EmojiStripper.strip(text)).isEqualTo(text);
    }

    @Test
    void emptyOrNull_passThrough() {
        assertThat(EmojiStripper.strip("")).isEmpty();
        assertThat(EmojiStripper.strip(null)).isNull();
    }
}
