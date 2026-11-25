package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ToolRepliesTest {

    @Test
    void choicesShown_withTheTypedName_quotesIt() {
        assertThat(ToolReplies.choicesShown("talhão", "Pivô")).contains("para 'Pivô'");
    }

    @Test
    void choicesShown_withBlankOrNullTypedName_hasNoEmptyQuotes() {
        for (String typed : new String[] { null, "", "   " }) {
            String text = ToolReplies.choicesShown("talhão", typed);

            assertThat(text).doesNotContain("''").contains("registro de talhão").contains("botões");
        }
    }
}
