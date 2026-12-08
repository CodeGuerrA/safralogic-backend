package com.safralogic.backend.modules.soilanalysis.infrastructure.pdf.redaction;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.producer.application.validator.DocumentNumberValidator;
import com.safralogic.backend.modules.soilanalysis.domain.enums.PersonalDataKind;
import com.safralogic.backend.modules.soilanalysis.domain.model.PersonalDataTerms;

import jakarta.validation.Validation;

/**
 * O detector com o validador de verdade do cadastro de produtor (o mesmo dígito verificador): CPF ou CNPJ com dígito
 * errado é número do laudo, não documento, e não pode ser coberto.
 */
class PersonalDataDetectorTest {

    private final PersonalDataDetector detector = new PersonalDataDetector(
            new DocumentNumberValidator(Validation.buildDefaultValidatorFactory().getValidator()));

    private List<String> found(String text, PersonalDataTerms terms) {
        return detector.find(text, terms).stream()
                .map(match -> match.kind() + ":" + text.substring(match.start(), match.end()))
                .toList();
    }

    private List<String> found(String text) {
        return found(text, PersonalDataTerms.none());
    }

    @Test
    void cpf_validWithOrWithoutPunctuation_isFound() {
        assertThat(found("CPF: 529.982.247-25 emitido")).containsExactly("CPF:529.982.247-25");
        assertThat(found("cpf 52998224725.")).containsExactly("CPF:52998224725");
    }

    @Test
    void cpf_wrongCheckDigit_isLeftAlone() {
        assertThat(found("CPF: 529.982.247-26")).isEmpty();
    }

    @Test
    void cnpj_validWithOrWithoutPunctuation_isFound() {
        assertThat(found("CNPJ 11.222.333/0001-81")).containsExactly("CNPJ:11.222.333/0001-81");
        assertThat(found("CNPJ 11222333000181")).containsExactly("CNPJ:11222333000181");
    }

    @Test
    void cnpj_wrongCheckDigit_isLeftAlone() {
        assertThat(found("CNPJ 11.222.333/0001-82")).isEmpty();
    }

    @Test
    void email_isFound() {
        assertThat(found("contato: maria.souza+laudo@exemplo.com.br,")).containsExactly(
                "EMAIL:maria.souza+laudo@exemplo.com.br");
    }

    @Test
    void phone_brazilianFormats_areFound() {
        assertThat(found("Fone (51) 3717 7500")).containsExactly("PHONE:(51) 3717 7500");
        assertThat(found("cel (34) 99876-5432")).containsExactly("PHONE:(34) 99876-5432");
        assertThat(found("tel 34 3232-1000")).containsExactly("PHONE:34 3232-1000");
        assertThat(found("whats +55 34 99876-5432")).containsExactly("PHONE:+55 34 99876-5432");
    }

    @Test
    void soilReportNumbers_areNotTakenForPersonalData() {
        // Linhas de laudos de verdade: profundidade, amostra, teores com vírgula, inteiros em fila.
        assertThat(found("0-20 cm 1,95 0,74 94 0,31 5,80 8,6 24,0 420")).isEmpty();
        assertThat(found("122913/19 52 Classe 2 5,4 5,7 7,8 236 4,5 0,1 11,8 4,7")).isEmpty();
        assertThat(found("Fe 23 2300 2100 Mn 30 32")).isEmpty();
        assertThat(found("Laudo 2026-1177 Emissão 25/08/2026 CEP 96.815-900")).isEmpty();
        assertThat(found("CREA-MG 92.117/D CRQ 12.884")).isEmpty();
    }

    @Test
    void knownTerm_matchesIgnoringAccentCaseAndLetterSpacing() {
        PersonalDataTerms terms = PersonalDataTerms.of(List.of("José Pereira da Silva"), List.of("Fazenda Boa Vista"));

        assertThat(found("Produtor: Jose Pereira · Fazenda Boa Vista · Talhão 01", terms))
                .containsExactlyInAnyOrder("KNOWN_TERM:Jose Pereira", "KNOWN_TERM:Fazenda Boa Vista");
        // Fonte com espaçamento largo: o extrator de texto devolve as letras separadas.
        assertThat(found("NOME: JOS E PE RE IRA", terms)).containsExactly("KNOWN_TERM:JOS E PE RE IRA");
    }

    /*
     * O rodapé do laudo da UNISC (dataset-ouro): telefone fixo e e-mail de função do laboratório não são de pessoa
     * natural (LGPD art. 5º, I). Cobri-los trocava as 2 páginas por imagem, o texto sumia do PDF e o modelo lia errado
     * a tabela de métodos (K por NH4Cl 1M virou Mehlich-1).
     */
    @Test
    void laboratoryContact_isLeftAlone() {
        String footer = "UNISC / Central Analítica Av. Independência, 2293 - Bloco 11 - 96.815-900 - Santa Cruz do Sul"
                + " (RS) ' (51) 3717 7500\n"
                + "w w w .unisc.br/centralanalitica + central@unisc.br";

        assertThat(found(footer)).isEmpty();
    }

    @Test
    void roleMailbox_isLeftAlone_personalMailboxIsStillFound() {
        assertThat(found("laudos: atendimento@labsolo.com.br")).isEmpty();
        assertThat(found("contato@lab.com.br; maria.souza@lab.com.br"))
                .containsExactly("EMAIL:maria.souza@lab.com.br");
    }

    @Test
    void personContact_onTheLineBelowTheLaboratory_isStillFound() {
        String header = "Laboratório de Análise de Solos - (34) 3232-1000\n"
                + "Cliente: José Pereira  Fone (34) 3232-1555  cel (34) 99876-5432  jose.pereira@gmail.com";

        assertThat(found(header)).containsExactly("PHONE:(34) 3232-1555", "PHONE:(34) 99876-5432",
                "EMAIL:jose.pereira@gmail.com");
    }

    /** Celular pode ser de uma pessoa da equipe: continua coberto mesmo na linha do laboratório. */
    @Test
    void mobilePhone_onTheLaboratoryLine_isStillFound() {
        assertThat(found("Laboratório de Solos - WhatsApp (34) 99876-5432"))
                .containsExactly("PHONE:(34) 99876-5432");
    }

    @Test
    void knownTerm_insideALongerWord_isLeftAlone() {
        PersonalDataTerms terms = PersonalDataTerms.of(List.of(), List.of("Fazenda Boa Vista"));

        assertThat(found("Boa Vistanova", terms)).isEmpty();
    }
}
