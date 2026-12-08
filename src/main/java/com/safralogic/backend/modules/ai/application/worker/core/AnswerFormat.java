package com.safralogic.backend.modules.ai.application.worker.core;

/**
 * Regra comum de formato das respostas que a pessoa lê no chat. Fonte única: antes, cada especialista dizia uma
 * coisa (ou nada) e a saída variava de rota para rota. O chat desenha bem exatamente estas formas: primeira linha
 * que já responde, títulos por assunto, tabela numérica com a unidade no cabeçalho e a seção "Fontes" como chips.
 * As instruções próprias do especialista vêm antes e vencem quando definem uma estrutura fixa.
 */
public final class AnswerFormat {

    public static final String RULE = """
            ANSWER FORMAT (applies to every answer the person reads; your own instructions above win when they define
            a fixed structure, and it does not apply when you only ask for one missing piece of data or when the rules
            above require a marker or a fixed text, which you then send exactly as required):
            - The first line answers directly, in one short sentence. Details come after it, never before.
            - Use `##` headings only when the answer covers more than one subject, one heading per subject.
            - Lists of records and comparisons go in a Markdown table, one record per row, with the unit in the column
              header (for example "Área (ha)"), never repeated in each cell.
            - Numbers always in Brazilian format and with their unit: 1.234,5; 12,5 %; R$ 3.400,00; 2,5 t/ha.
            - When data came from an external source, end with a `## Fontes` section listing each one as a Markdown
              link [name](url). Never invent a source; with no external source, leave the section out.
            - Short paragraphs. No emoji, no arrows, no internal IDs, no filler, no English in the text.
            - No exclamation marks: state the fact plainly ("Você não tem alerta aberto."), never cheer it up.
            - Never write a portal route or path ("/estoque", "/talhoes/1") in your own text: name the menu and the
              screen as the person sees them ("no menu Estoque, botão Cadastrar insumo"). Links a tool returned
              stay as they came.
            """;

    private AnswerFormat() {
    }

    /** O prompt do especialista seguido da regra comum. */
    public static String withRule(String prompt) {
        return prompt + "\n\n" + RULE;
    }
}
